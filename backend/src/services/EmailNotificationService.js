'use strict';

const tls = require('tls');
const axios = require('axios');
const env = require('../config/env');

class EmailNotificationService {
  getSmtpCredentials() {
    const user = String(env.smtpUser || env.imapUser || '').trim();
    const pass = String(env.smtpPassword || env.imapPassword || '').trim();
    return { user, pass, host: env.smtpHost || 'smtp.gmail.com', port: Number(env.smtpPort) || 465 };
  }

  getOwnerEmail() {
    const owner = String(env.ownerNotifyEmail || '').trim();
    if (owner) return owner;
    return this.getSmtpCredentials().user;
  }

  isResendConfigured() {
    return Boolean(String(process.env.RESEND_API_KEY || env.resendApiKey || '').trim());
  }

  isSmtpConfigured() {
    const { user, pass } = this.getSmtpCredentials();
    return Boolean(user && pass);
  }

  isConfigured() {
    return this.isResendConfigured() || this.isSmtpConfigured();
  }

  async sendViaResend({ to, subject, text }) {
    const key = String(process.env.RESEND_API_KEY || env.resendApiKey || '').trim();
    if (!key) return { ok: false, delivery: 'none' };
    await axios.post(
      'https://api.resend.com/emails',
      {
        from: process.env.RESEND_FROM_EMAIL || env.resendFromEmail || 'Nexus Studios <no-reply@nexus-app.local>',
        to: [to],
        subject,
        text,
      },
      {
        headers: {
          Authorization: `Bearer ${key}`,
          'Content-Type': 'application/json',
        },
        timeout: 8000,
      }
    );
    return { ok: true, delivery: 'resend' };
  }

  sendViaSmtpTls({ to, subject, text }) {
    const { user, pass, host, port } = this.getSmtpCredentials();
    if (!user || !pass) return Promise.resolve({ ok: false, delivery: 'none' });

    return new Promise((resolve, reject) => {
      const socket = tls.connect({ host, port, servername: host, rejectUnauthorized: true }, () => {});
      socket.setTimeout(10000);

      let buffer = '';
      let step = 0;
      let finished = false;

      const finish = (err, result) => {
        if (finished) return;
        finished = true;
        try { socket.end(); socket.destroy(); } catch {}
        if (err) reject(err);
        else resolve(result);
      };

      const sendLine = (line) => socket.write(`${line}\r\n`);
      const safeHeader = (s) => String(s || '').replace(/[\r\n]/g, ' ').trim();
      const encodedSubject = `=?UTF-8?B?${Buffer.from(safeHeader(subject), 'utf8').toString('base64')}?=`;
      const bodyLines = String(text || '').replace(/\r?\n/g, '\r\n').replace(/^\./gm, '..');

      socket.on('timeout', () => finish(new Error('SMTP timeout')));
      socket.on('error', (err) => finish(err));
      socket.on('data', (chunk) => {
        buffer += chunk.toString('utf8');
        if (!/(?:^|\r\n)\d{3} [^\r\n]*\r\n$/.test(buffer)) return;
        const code = parseInt(buffer.slice(-400).match(/(\d{3}) [^\r\n]*\r\n$/)?.[1] || '0', 10);
        buffer = '';

        if (code >= 400) {
          return finish(new Error(`SMTP error ${code} at step ${step}`));
        }

        if (step === 0 && code === 220) {
          step = 1;
          sendLine('EHLO nexus-studios.app');
        } else if (step === 1 && code === 250) {
          step = 2;
          sendLine('AUTH LOGIN');
        } else if (step === 2 && code === 334) {
          step = 3;
          sendLine(Buffer.from(user, 'utf8').toString('base64'));
        } else if (step === 3 && code === 334) {
          step = 4;
          sendLine(Buffer.from(pass, 'utf8').toString('base64'));
        } else if (step === 4 && code === 235) {
          step = 5;
          sendLine(`MAIL FROM:<${user}>`);
        } else if (step === 5 && code === 250) {
          step = 6;
          sendLine(`RCPT TO:<${safeHeader(to)}>`);
        } else if (step === 6 && code === 250) {
          step = 7;
          sendLine('DATA');
        } else if (step === 7 && code === 354) {
          step = 8;
          const msg = [
            `From: Nexus Studios <${user}>`,
            `To: <${safeHeader(to)}>`,
            `Subject: ${encodedSubject}`,
            'MIME-Version: 1.0',
            'Content-Type: text/plain; charset=UTF-8',
            '',
            bodyLines,
            '.',
          ].join('\r\n');
          sendLine(msg);
        } else if (step === 8 && code === 250) {
          step = 9;
          sendLine('QUIT');
          finish(null, { ok: true, delivery: 'smtp' });
        }
      });
    });
  }

  async sendEmail({ to, subject, text }) {
    const recipient = String(to || '').trim();
    if (!recipient || !recipient.includes('@')) {
      return { ok: false, delivery: 'none' };
    }

    if (this.isResendConfigured()) {
      try {
        return await this.sendViaResend({ to: recipient, subject, text });
      } catch (err) {
        console.warn('[EmailNotify] Resend failed:', err.message);
      }
    }

    if (this.isSmtpConfigured()) {
      try {
        return await this.sendViaSmtpTls({ to: recipient, subject, text });
      } catch (err) {
        console.warn('[EmailNotify] SMTP failed:', err.message);
      }
    }

    return { ok: false, delivery: 'none' };
  }

  async sendOtpEmail(email, code) {
    return this.sendEmail({
      to: email,
      subject: 'Tu código de verificación · Nexus Studios',
      text: `Tu código de verificación es: ${code}\n\nExpira en 10 minutos. Si no solicitaste este código, ignora este mensaje.`,
    });
  }

  async notifyOwnerPaymentReported(payment) {
    const owner = this.getOwnerEmail();
    if (!owner || !payment) return { ok: false, delivery: 'none' };
    return this.sendEmail({
      to: owner,
      subject: `Nuevo pago reportado · ${payment.amount} ${payment.currency}`,
      text: [
        'Se reportó un nuevo pago en Nexus Studios:',
        `- ID: ${payment.id}`,
        `- Usuario: ${payment.user_id}`,
        `- Método: ${payment.payment_method}`,
        `- Monto: ${payment.amount} ${payment.currency}`,
        `- Referencia: ${payment.reference_id || 'N/A'}`,
        `- Estado: ${payment.status}`,
      ].join('\n'),
    });
  }

  async notifyPaymentApproved(payment) {
    if (!payment) return { ok: false, delivery: 'none' };
    const tasks = [];
    const owner = this.getOwnerEmail();
    if (owner) {
      tasks.push(
        this.sendEmail({
          to: owner,
          subject: `Pago aprobado · ${payment.amount} ${payment.currency}`,
          text: `Pago confirmado automáticamente/por admin:\n- Usuario: ${payment.user_id}\n- Método: ${payment.payment_method}\n- Monto: ${payment.amount} ${payment.currency}\n- Referencia: ${payment.reference_id || 'N/A'}`,
        })
      );
    }
    const customer = String(payment.user_id || '').trim();
    if (customer.includes('@')) {
      tasks.push(
        this.sendEmail({
          to: customer,
          subject: 'Pago confirmado · Plan Profesional activo | Nexus Studios',
          text: [
            '¡Gracias por tu compra en Nexus Studios!',
            '',
            `Tu pago fue aprobado y tu Plan Profesional ya está activo.`,
            `- Referencia: ${payment.reference_id || payment.id}`,
            `- Método: ${payment.payment_method}`,
            `- Monto: ${payment.amount} ${payment.currency}`,
            '',
            'Puedes descargar tu recibo PDF desde Historial de pagos dentro de la app.',
          ].join('\n'),
        })
      );
    }
    await Promise.allSettled(tasks);
    return { ok: true, delivery: 'sent' };
  }
}

module.exports = new EmailNotificationService();
