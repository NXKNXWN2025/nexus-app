'use strict';

const imaps = require('imap-simple');
const simpleParser = require('mailparser').simpleParser;
const env = require('../config/env');
const paymentService = require('./PaymentService');

class EmailParserService {
  constructor() {
    this.connection = null;
    this.isProcessing = false;
    this.recentBankEmails = new Map(); // reference -> { reference, amount, receivedAt, used }
    this.EMAIL_TTL_MS = 24 * 60 * 60 * 1000; // 24 horas
    this.config = {
      imap: {
        user: env.imapUser,
        password: env.imapPassword,
        host: env.imapHost,
        port: env.imapPort,
        tls: true,
        tlsOptions: { rejectUnauthorized: env.imapTlsRejectUnauthorized },
        authTimeout: 10000,
        keepalive: true,
      },
    };
  }

  async startListening() {
    if (!this.config.imap.user || !this.config.imap.password) {
      console.warn('[EmailParser] IMAP no configurado.');
      return;
    }

    try {
      console.log(`[EmailParser] Conectando a ${this.config.imap.host}...`);
      this.connection = await imaps.connect(this.config);

      // Evita que un ECONNRESET de Gmail tumbe el servidor 24/7 y reconecta automáticamente
      this.connection.on('error', (err) => {
        console.warn('[EmailParser] Socket IMAP reiniciado:', err?.message || err);
        this.connection = null;
        setTimeout(() => this.startListening(), 15_000).unref();
      });
      this.connection.on('close', () => {
        if (this.connection) {
          this.connection = null;
          setTimeout(() => this.startListening(), 15_000).unref();
        }
      });

      await this.connection.openBox('INBOX');
      console.log('[EmailParser] Vigilante de correos activo.');

      this.connection.on('mail', () => {
        this.fetchUnseenEmails();
      });

      if (!this.pollTimer) {
        this.pollTimer = setInterval(() => this.fetchUnseenEmails(), 2 * 60 * 1000);
        this.pollTimer.unref();
      }
      this.fetchUnseenEmails();
    } catch (error) {
      console.error('[EmailParser] Error de conexión IMAP:', error.message);
      setTimeout(() => this.startListening(), 60_000).unref();
    }
  }

  async fetchUnseenEmails() {
    if (!this.connection || this.isProcessing) return;

    this.isProcessing = true;
    try {
      const messages = await this.connection.search(['UNSEEN'], {
        bodies: [''],
        markSeen: true,
      });

      for (const item of messages) {
        const allParts = item.parts.find((part) => part.which === '');
        if (!allParts) continue;

        const idHeader = `Imap-Id: ${item.attributes.uid}\r\n`;
        const mail = await simpleParser(idHeader + allParts.body);
        await this.processEmail(mail.subject || '', mail.text || mail.html || '');
      }
    } catch (error) {
      console.error('[EmailParser] Error buscando correos:', error.message);
    } finally {
      this.isProcessing = false;
    }
  }

  extractReference(bodyText) {
    // Soporta Bancaribe ("Referencia: 74393870") y demás bancos venezolanos
    const refMatch = bodyText.match(
      /(?:nro\.?\s*de\s*referencia|n[úu]mero\s*de\s*referencia|referencia|ref|recibo|comprobante)\s*:?\s*(?:nro\.?\s*)?(\d{4,14})/i
    );
    return refMatch ? refMatch[1] : null;
  }

  extractAmount(bodyText) {
    // Soporta Bancaribe ("Por el monto de: 4.800,00 Bolívares") y demás formatos (Bs., VES)
    const amountMatch = bodyText.match(
      /(?:por\s+el\s+monto\s+de|monto\s+de|monto|importe|por)\s*:?\s*(?:bs\.?s?|ves|bol[íi]vares)?\s*([\d.,]+)/i
    );
    if (!amountMatch) return null;
    let raw = amountMatch[1].trim();
    // Si tiene punto de miles y coma decimal (ej. 4.800,00 -> 4800.00)
    if (raw.includes('.') && raw.includes(',')) {
      raw = raw.replace(/\./g, '').replace(',', '.');
    } else if (raw.includes(',')) {
      raw = raw.replace(',', '.');
    }
    const parsed = parseFloat(raw);
    return Number.isNaN(parsed) ? null : parsed;
  }

  amountsMatch(expected, detected, tolerance = null) {
    if (expected == null || detected == null) return false;
    const exp = Number(expected);
    const det = Number(detected);
    if (!Number.isFinite(exp) || !Number.isFinite(det) || exp <= 0 || det <= 0) return false;
    const tol = tolerance !== null ? tolerance : (exp > 50 ? Math.max(1.0, exp * 0.02) : 0.01);
    return Math.abs(exp - det) <= tol;
  }

  referencesMatch(a, b) {
    const cleanA = String(a || '').trim();
    const cleanB = String(b || '').trim();
    if (!cleanA || !cleanB) return false;
    if (cleanA === cleanB) return true;
    // Coincidencia por sufijo solo permitida con mínimo 6 dígitos (antifraude)
    if (cleanA.length >= 6 && cleanB.length >= 6) {
      return cleanA.endsWith(cleanB) || cleanB.endsWith(cleanA);
    }
    return false;
  }

  pruneRecentEmails() {
    const cutoff = Date.now() - this.EMAIL_TTL_MS;
    for (const [ref, entry] of this.recentBankEmails.entries()) {
      if (entry.receivedAt < cutoff || entry.used) {
        this.recentBankEmails.delete(ref);
      }
    }
  }

  recordIncomingEmail(reference, detectedAmount) {
    this.pruneRecentEmails();
    const cleanRef = String(reference || '').trim();
    if (!cleanRef) return;
    if (!this.recentBankEmails.has(cleanRef)) {
      this.recentBankEmails.set(cleanRef, {
        reference: cleanRef,
        amount: detectedAmount,
        receivedAt: Date.now(),
        used: false,
      });
    }
  }

  /**
   * Permite validar de inmediato cuando el correo de Bancaribe llegó ANTES
   * de que el usuario escribiera la referencia en la app (ventana de 24 h).
   */
  consumeMatchingRecentEmail(reference, expectedAmount = null) {
    this.pruneRecentEmails();
    const cleanRef = String(reference || '').trim();
    if (!cleanRef) return null;

    for (const [key, entry] of this.recentBankEmails.entries()) {
      const refMatches = this.referencesMatch(key, cleanRef);
      if (refMatches && !entry.used && this.amountsMatch(expectedAmount, entry.amount)) {
        entry.used = true;
        this.recentBankEmails.delete(key);
        return entry;
      }
    }
    return null;
  }

  async processEmail(subject, bodyText) {
    const reference = this.extractReference(bodyText);
    if (!reference) return;

    const detectedAmount = this.extractAmount(bodyText);
    console.log(
      `[EmailParser] Referencia detectada: ${reference}, monto: ${detectedAmount ?? 'N/A'}`
    );

    this.recordIncomingEmail(reference, detectedAmount);
    await this.crossReferenceWithDatabase(reference, detectedAmount);
  }

  async crossReferenceWithDatabase(reference, detectedAmount) {
    try {
      const pendingPayments = await paymentService.getPendingPayments();
      const cleanRef = String(reference || '').trim();
      const payment = pendingPayments.find((p) => {
        const pRef = String(p.reference || '').trim();
        return pRef && this.referencesMatch(pRef, cleanRef);
      });

      if (!payment) {
        console.log(`[EmailParser] Sin pago pendiente para referencia ${reference}.`);
        return;
      }

      if (!this.amountsMatch(payment.amount, detectedAmount)) {
        console.warn(
          `[EmailParser] Monto no coincide para ref ${reference}: esperado=${payment.amount}, detectado=${detectedAmount}`
        );
        return;
      }

      if (Number(payment.amount) < env.minManualPaymentAmount) {
        console.warn(`[EmailParser] Monto por debajo del mínimo para ref ${reference}.`);
        return;
      }

      const result = await paymentService.approvePayment(payment.id, { referenceId: reference });

      if (result.ok) {
        console.log(
          `[EmailParser] Pago ${payment.id} aprobado automáticamente. Premium: ${result.premiumActivated}`
        );
      } else {
        console.log(`[EmailParser] No se pudo aprobar ${payment.id}: ${result.message}`);
      }
    } catch (error) {
      console.error('[EmailParser] Error cruzando referencia:', error.message);
    }
  }
}

module.exports = new EmailParserService();
