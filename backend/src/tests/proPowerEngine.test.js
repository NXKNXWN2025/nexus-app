const proPowerEngine = require('../services/proPowerEngine');

describe('Pro Power Engine ($20/mo Flagship Suite)', () => {
  test('genera archivos DOCX, XLSX y PPTX binarios ZIP válidos (PK header)', () => {
    const docx = proPowerEngine.createDocxBuffer('Informe Clínico', '## Introducción\nContenido de prueba APA 7.');
    const xlsx = proPowerEngine.createXlsxBuffer('Datos', [['Paciente', 'PHQ9'], ['Ana', 12], ['Luis', 6]]);
    const pptx = proPowerEngine.createPptxBuffer('Defensa', [{ title: 'Marco Teórico', bullets: ['Punto 1', 'Punto 2'] }]);

    for (const buf of [docx, xlsx, pptx]) {
      expect(Buffer.isBuffer(buf)).toBe(true);
      expect(buf.length).toBeGreaterThan(200);
      expect(buf[0]).toBe(0x50); // 'P'
      expect(buf[1]).toBe(0x4b); // 'K'
      expect(buf[2]).toBe(0x03);
      expect(buf[3]).toBe(0x04);
    }
  });

  test('calcula estadísticos descriptivos y correlación de Pearson exactos desde CSV', () => {
    const csv = [
      'Paciente,PHQ9,GAD7',
      'P1,10,8',
      'P2,14,12',
      'P3,18,16',
      'P4,22,20',
    ].join('\n');

    const res = proPowerEngine.computeExactCsvStats(csv);
    expect(res).not.toBeNull();
    expect(res.rowCount).toBe(4);
    const phq = res.stats.find((s) => s.column === 'PHQ9');
    expect(phq.mean).toBe(16);
    expect(phq.median).toBe(16);
    expect(phq.min).toBe(10);
    expect(phq.max).toBe(22);
    expect(res.correlations[0].r).toBe(1);
  });
});
