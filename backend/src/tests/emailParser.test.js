'use strict';

const emailParser = require('../services/EmailParserService');

describe('EmailParserService (Bancaribe Pago Móvil)', () => {
  test('extrae referencia y monto exacto de un correo real de Bancaribe', () => {
    const bancaribeBody = `
      Sr(a) ARIAS MARQUEZ JHON JAVIER

      Bancaribe se complace en informarle que el 07 de Diciembre de 2026 a las 1:27:13 PM
      El Sr(a) Cachaldora Castillo Teresa Isabel, desde Mi Conexíón Bancaribe Digital realizó un pago móvil a su :
      No. 04147905984
      Referencia: 74393870
      Por el monto de: 4.800,00 Bolívares
    `;

    expect(emailParser.extractReference(bancaribeBody)).toBe('74393870');
    expect(emailParser.extractAmount(bancaribeBody)).toBe(4800);
    expect(emailParser.amountsMatch(4800, 4800)).toBe(true);
    expect(emailParser.amountsMatch(4800, 4700)).toBe(false);
  });

  test('guarda correos 24h y valida cruce bidireccional una sola vez (antifraude)', () => {
    emailParser.recordIncomingEmail('74393870', 4800);

    // Primera validación coincide y consume el correo
    const firstMatch = emailParser.consumeMatchingRecentEmail('74393870', 4800);
    expect(firstMatch).not.toBeNull();
    expect(firstMatch.reference).toBe('74393870');

    // Segunda validación con la misma referencia debe fallar (no reutilizable)
    const replayMatch = emailParser.consumeMatchingRecentEmail('74393870', 4800);
    expect(replayMatch).toBeNull();
  });

  test('rechaza montos faltantes (null) y sufijos cortos menores a 6 dígitos', () => {
    expect(emailParser.amountsMatch(4800, null)).toBe(false);
    expect(emailParser.amountsMatch(null, 4800)).toBe(false);
    expect(emailParser.amountsMatch(4800, 0)).toBe(false);

    expect(emailParser.referencesMatch('74393870', '3870')).toBe(false);
    expect(emailParser.referencesMatch('74393870', '393870')).toBe(true);
    expect(emailParser.referencesMatch('1234', '1234')).toBe(true);
  });
});
