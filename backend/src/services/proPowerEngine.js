const zlib = require('zlib');
const aiProxyService = require('./aiProxyService');

// ─── Minimal Pure-Node ZIP Builder (for valid DOCX / PPTX / XLSX) ────────────
const CRC_TABLE = (() => {
  const table = new Uint32Array(256);
  for (let i = 0; i < 256; i++) {
    let c = i;
    for (let k = 0; k < 8; k++) {
      c = (c & 1) ? (0xedb88320 ^ (c >>> 1)) : (c >>> 1);
    }
    table[i] = c >>> 0;
  }
  return table;
})();

function crc32(buf) {
  let c = 0xffffffff;
  for (let i = 0; i < buf.length; i++) {
    c = CRC_TABLE[(c ^ buf[i]) & 0xff] ^ (c >>> 8);
  }
  return (c ^ 0xffffffff) >>> 0;
}

function buildZipBuffer(entries) {
  const localParts = [];
  const centralParts = [];
  let offset = 0;

  for (const entry of entries) {
    const nameBuf = Buffer.from(entry.name, 'utf8');
    const rawBuf = Buffer.isBuffer(entry.content) ? entry.content : Buffer.from(String(entry.content), 'utf8');
    const compBuf = zlib.deflateRawSync(rawBuf);
    const checksum = crc32(rawBuf);

    const localHeader = Buffer.alloc(30);
    localHeader.writeUInt32LE(0x04034b50, 0);
    localHeader.writeUInt16LE(20, 4);
    localHeader.writeUInt16LE(0, 6);
    localHeader.writeUInt16LE(8, 8);
    localHeader.writeUInt16LE(0, 10);
    localHeader.writeUInt16LE(0, 12);
    localHeader.writeUInt32LE(checksum, 14);
    localHeader.writeUInt32LE(compBuf.length, 18);
    localHeader.writeUInt32LE(rawBuf.length, 22);
    localHeader.writeUInt16LE(nameBuf.length, 26);
    localHeader.writeUInt16LE(0, 28);

    localParts.push(localHeader, nameBuf, compBuf);

    const centralHeader = Buffer.alloc(46);
    centralHeader.writeUInt32LE(0x02014b50, 0);
    centralHeader.writeUInt16LE(20, 4);
    centralHeader.writeUInt16LE(20, 6);
    centralHeader.writeUInt16LE(0, 8);
    centralHeader.writeUInt16LE(8, 10);
    centralHeader.writeUInt16LE(0, 12);
    centralHeader.writeUInt16LE(0, 14);
    centralHeader.writeUInt32LE(checksum, 16);
    centralHeader.writeUInt32LE(compBuf.length, 20);
    centralHeader.writeUInt32LE(rawBuf.length, 24);
    centralHeader.writeUInt16LE(nameBuf.length, 28);
    centralHeader.writeUInt16LE(0, 30);
    centralHeader.writeUInt16LE(0, 32);
    centralHeader.writeUInt16LE(0, 34);
    centralHeader.writeUInt16LE(0, 36);
    centralHeader.writeUInt32LE(0, 38);
    centralHeader.writeUInt32LE(offset, 42);

    centralParts.push(centralHeader, nameBuf);
    offset += localHeader.length + nameBuf.length + compBuf.length;
  }

  const centralBuf = Buffer.concat(centralParts);
  const eocd = Buffer.alloc(22);
  eocd.writeUInt32LE(0x06054b50, 0);
  eocd.writeUInt16LE(0, 4);
  eocd.writeUInt16LE(0, 6);
  eocd.writeUInt16LE(entries.length, 8);
  eocd.writeUInt16LE(entries.length, 10);
  eocd.writeUInt32LE(centralBuf.length, 12);
  eocd.writeUInt32LE(offset, 16);
  eocd.writeUInt16LE(0, 20);

  return Buffer.concat([...localParts, centralBuf, eocd]);
}

function xmlEsc(str) {
  return String(str || '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&apos;');
}

// ─── Real DOCX Generator (APA 7 Clean Structure) ──────────────────────────────
function createDocxBuffer(title, bodyText) {
  const cleanLines = String(bodyText || '')
    .replace(/```[a-zA-Z0-9]*\n?/g, '')
    .replace(/```/g, '')
    .split(/\r?\n/);

  const paragraphsXml = [
    `<w:p><w:pPr><w:jc w:val="center"/></w:pPr><w:r><w:rPr><w:b/><w:sz w:val="32"/></w:rPr><w:t>${xmlEsc(title)}</w:t></w:r></w:p>`,
    `<w:p><w:pPr><w:jc w:val="center"/></w:pPr><w:r><w:rPr><w:sz w:val="20"/><w:color w:val="666666"/></w:rPr><w:t>Generado por Nexus Pro · ${xmlEsc(new Date().toISOString().slice(0, 10))}</w:t></w:r></w:p>`,
    `<w:p/>`,
  ];

  for (const rawLine of cleanLines) {
    const trimmed = rawLine.trim();
    if (!trimmed) {
      paragraphsXml.push('<w:p/>');
      continue;
    }
    const isHeading = /^#{1,3}\s+/.test(trimmed);
    const text = trimmed.replace(/^#{1,6}\s+/, '').replace(/\*\*(.*?)\*\*/g, '$1').replace(/\*(.*?)\*/g, '$1');
    if (isHeading) {
      paragraphsXml.push(
        `<w:p><w:pPr><w:spacing w:before="200" w:after="100"/></w:pPr><w:r><w:rPr><w:b/><w:sz w:val="26"/></w:rPr><w:t xml:space="preserve">${xmlEsc(text)}</w:t></w:r></w:p>`
      );
    } else {
      paragraphsXml.push(
        `<w:p><w:pPr><w:spacing w:line="360" w:lineRule="auto" w:after="120"/></w:pPr><w:r><w:rPr><w:sz w:val="24"/></w:rPr><w:t xml:space="preserve">${xmlEsc(text)}</w:t></w:r></w:p>`
      );
    }
  }

  const documentXml = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>
    ${paragraphsXml.join('\n')}
    <w:sectPr><w:pgSz w:w="12240" w:h="15840"/><w:pgMar w:top="1440" w:right="1440" w:bottom="1440" w:left="1440"/></w:sectPr>
  </w:body>
</w:document>`;

  return buildZipBuffer([
    {
      name: '[Content_Types].xml',
      content: `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>`,
    },
    {
      name: '_rels/.rels',
      content: `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>`,
    },
    {
      name: 'word/document.xml',
      content: documentXml,
    },
  ]);
}

// ─── Real XLSX Generator (Structured Multi-Row Spreadsheet) ───────────────────
function createXlsxBuffer(sheetName, rows) {
  const safeRows = Array.isArray(rows) && rows.length > 0 ? rows : [['Columna', 'Valor'], ['Sin datos', '0']];
  const colLetter = (idx) => {
    let n = idx + 1;
    let out = '';
    while (n > 0) {
      const rem = (n - 1) % 26;
      out = String.fromCharCode(65 + rem) + out;
      n = Math.floor((n - 1) / 26);
    }
    return out;
  };

  const rowsXml = safeRows.map((row, rIdx) => {
    const cells = (Array.isArray(row) ? row : [row]).map((val, cIdx) => {
      const ref = `${colLetter(cIdx)}${rIdx + 1}`;
      const num = typeof val === 'number' ? val : (String(val).trim() !== '' && !Number.isNaN(Number(val)) ? Number(val) : null);
      if (num !== null && Number.isFinite(num)) {
        return `<c r="${ref}"><v>${num}</v></c>`;
      }
      return `<c r="${ref}" t="inlineStr"><is><t>${xmlEsc(val)}</t></is></c>`;
    }).join('');
    return `<row r="${rIdx + 1}">${cells}</row>`;
  }).join('\n');

  const safeSheet = xmlEsc(String(sheetName || 'Nexus').slice(0, 28));
  return buildZipBuffer([
    {
      name: '[Content_Types].xml',
      content: `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>`,
    },
    {
      name: '_rels/.rels',
      content: `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>`,
    },
    {
      name: 'xl/workbook.xml',
      content: `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets><sheet name="${safeSheet}" sheetId="1" r:id="rId1"/></sheets>
</workbook>`,
    },
    {
      name: 'xl/_rels/workbook.xml.rels',
      content: `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>`,
    },
    {
      name: 'xl/worksheets/sheet1.xml',
      content: `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <sheetData>${rowsXml}</sheetData>
</worksheet>`,
    },
  ]);
}

// ─── Real PPTX Generator (Clean Monochrome Executive Slides) ──────────────────
function createPptxBuffer(deckTitle, slides) {
  const safeSlides = Array.isArray(slides) && slides.length > 0
    ? slides.slice(0, 15)
    : [{ title: deckTitle || 'Presentación Nexus', bullets: ['Resumen generado por Nexus Pro'] }];

  const files = [];
  const slideOverrides = [];
  const presRels = [];
  const sldIdList = [];

  safeSlides.forEach((s, idx) => {
    const n = idx + 1;
    const rId = `rId${n + 1}`;
    slideOverrides.push(`<Override PartName="/ppt/slides/slide${n}.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/>`);
    presRels.push(`<Relationship Id="${rId}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide${n}.xml"/>`);
    sldIdList.push(`<p:sldId id="${255 + n}" r:id="${rId}"/>`);

    const bulletsXml = (Array.isArray(s.bullets) ? s.bullets : []).slice(0, 6).map((b) =>
      `<a:p><a:r><a:rPr lang="es-ES" sz="2000"><a:solidFill><a:srgbClr val="E5E5EA"/></a:solidFill></a:rPr><a:t>• ${xmlEsc(b)}</a:t></a:r></a:p>`
    ).join('');

    const slideXml = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld>
    <p:bg><p:bgPr><a:solidFill><a:srgbClr val="0B0B0E"/></a:solidFill><a:effectLst/></p:bgPr></p:bg>
    <p:spTree>
      <p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>
      <p:grpSpPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="0" cy="0"/><a:chOff x="0" y="0"/><a:chExt cx="0" cy="0"/></a:xfrm></p:grpSpPr>
      <p:sp>
        <p:nvSpPr><p:cNvPr id="2" name="Title"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>
        <p:spPr><a:xfrm><a:off x="685800" y="548640"/><a:ext cx="7772400" cy="914400"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></p:spPr>
        <p:txBody><a:bodyPr/><a:lstStyle/><a:p><a:r><a:rPr lang="es-ES" sz="3400" b="1"><a:solidFill><a:srgbClr val="FFFFFF"/></a:solidFill></a:rPr><a:t>${xmlEsc(s.title || `Diapositiva ${n}`)}</a:t></a:r></a:p></p:txBody>
      </p:sp>
      <p:sp>
        <p:nvSpPr><p:cNvPr id="3" name="Body"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>
        <p:spPr><a:xfrm><a:off x="685800" y="1645920"/><a:ext cx="7772400" cy="4572000"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></p:spPr>
        <p:txBody><a:bodyPr wrap="square"/><a:lstStyle/>${bulletsXml || '<a:p><a:r><a:t> </a:t></a:r></a:p>'}</p:txBody>
      </p:sp>
    </p:spTree>
  </p:cSld>
</p:sld>`;

    files.push({ name: `ppt/slides/slide${n}.xml`, content: slideXml });
  });

  files.push(
    {
      name: '[Content_Types].xml',
      content: `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>
  ${slideOverrides.join('\n  ')}
</Types>`,
    },
    {
      name: '_rels/.rels',
      content: `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
</Relationships>`,
    },
    {
      name: 'ppt/presentation.xml',
      content: `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:presentation xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:sldIdLst>${sldIdList.join('')}</p:sldIdLst>
  <p:sldSz cx="9144000" cy="6858000" type="screen4x3"/>
  <p:notesSz cx="6858000" cy="9144000"/>
</p:presentation>`,
    },
    {
      name: 'ppt/_rels/presentation.xml.rels',
      content: `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  ${presRels.join('\n  ')}
</Relationships>`,
    }
  );

  return buildZipBuffer(files);
}

// ─── #1 Deep Research Engine ──────────────────────────────────────────────────
async function runDeepResearch({ topic, depth = 'deep', language = 'es', clientContext = null }) {
  const cleanTopic = String(topic || '').trim();
  if (!cleanTopic) throw Object.assign(new Error('Tema de investigación vacío.'), { statusCode: 400 });

  const prompt = `Realiza una INVESTIGACIÓN PROFUNDA DE NIVEL ACADÉMICO Y PROFESIONAL sobre: "${cleanTopic}".
Usa búsqueda web actualizada y entrega un informe exhaustivo estructurado así:
1) RESUMEN EJECUTIVO
2) MARCO TEÓRICO Y EVIDENCIA ACTUAL (estudios recientes, cifras y consenso científico/profesional)
3) ANÁLISIS CRÍTICO, CONTRASTES Y PUNTOS CIEGOS
4) APLICACIÓN PRÁCTICA / RECOMENDACIONES CONCRETAS
5) REFERENCIAS Y FUENTES VERIFICABLES EN FORMATO APA 7 (con enlaces o fuentes reales cuando estén disponibles).`;

  const result = await aiProxyService.chatWithGemini({
    systemPrompt: 'Eres Nexus Deep Research, investigador senior multidisciplinario. Prioriza evidencia verificada, rigor metodológico, datos exactos y citas en APA 7.',
    messages: [{ role: 'user', content: prompt }],
    reasoningMode: 'deep',
    isProfessional: true,
    language,
    clientContext,
  });

  return {
    report: result.reply,
    model: result.model,
    topic: cleanTopic,
    generatedAt: new Date().toISOString(),
  };
}

// ─── #2 Multi-Document Project Chat (NotebookLM-style) ────────────────────────
async function runProjectDocumentsChat({ projectTitle = 'Proyecto', documents = [], question = '', history = [], language = 'es' }) {
  const cleanQ = String(question || '').trim();
  if (!cleanQ) throw Object.assign(new Error('Escribe una pregunta sobre tus documentos.'), { statusCode: 400 });

  const docsList = Array.isArray(documents) ? documents.slice(0, 12) : [];
  const docContextBlocks = [];
  const passthroughAttachments = [];

  for (let i = 0; i < docsList.length; i++) {
    const d = docsList[i] || {};
    const title = String(d.title || `Documento ${i + 1}`).trim();
    if (d.text && String(d.text).trim()) {
      docContextBlocks.push(`=== DOCUMENTO ${i + 1}: ${title} ===\n${String(d.text).trim().slice(0, 14000)}`);
    } else if (d.data && d.mimeType) {
      passthroughAttachments.push({ data: d.data, mimeType: d.mimeType });
      docContextBlocks.push(`=== DOCUMENTO ADJUNTO ${i + 1}: ${title} (${d.mimeType}) ===`);
    }
  }

  const sysPrompt = `Eres Nexus Workspace (análisis cruzado multi-documento para "${projectTitle}").
Analiza TODOS los documentos cargados en este proyecto de forma integrada. Cuando respondas, cita explícitamente de qué documento proviene cada hallazgo (ej. "[Documento 1: ...]"). Si algo no aparece en los documentos, indícalo claramente.

${docContextBlocks.join('\n\n')}`;

  const safeHistory = Array.isArray(history) ? history.slice(-10) : [];
  const result = await aiProxyService.chatWithGemini({
    systemPrompt: sysPrompt,
    messages: [...safeHistory, { role: 'user', content: cleanQ }],
    attachments: passthroughAttachments,
    reasoningMode: 'deep',
    isProfessional: true,
    language,
  });

  return {
    reply: result.reply,
    model: result.model,
    documentCount: docsList.length,
  };
}

// ─── #3 Real Office File Generator (.docx / .pptx / .xlsx) ────────────────────
async function generateOfficeDocument({ format = 'docx', title = 'Documento Nexus', instructions = '', language = 'es' }) {
  const fmt = String(format || 'docx').toLowerCase().trim();
  const cleanTitle = String(title || 'Documento Nexus').trim().slice(0, 80);
  const cleanInst = String(instructions || cleanTitle).trim();
  const safeBase = cleanTitle.replace(/[^a-zA-Z0-9_-]/g, '_').slice(0, 40) || 'Nexus_Doc';

  if (fmt === 'pptx') {
    const res = await aiProxyService.chatWithGemini({
      systemPrompt: 'Devuelve ÚNICAMENTE un JSON válido sin markdown con la forma: {"slides":[{"title":"...","bullets":["...","..."]}]}. Crea entre 6 y 9 diapositivas profesionales, claras y listas para exponer.',
      messages: [{ role: 'user', content: `Crea una presentación ejecutiva sobre "${cleanTitle}". Instrucciones: ${cleanInst}` }],
      reasoningMode: 'deep',
      isProfessional: true,
      language,
    });
    let slides = [];
    try {
      const match = String(res.reply || '').match(/\{[\s\S]*\}/);
      const parsed = JSON.parse(match ? match[0] : res.reply);
      if (Array.isArray(parsed.slides)) slides = parsed.slides;
    } catch {
      slides = [
        { title: cleanTitle, bullets: String(res.reply || '').split('\n').filter((l) => l.trim()).slice(0, 5) },
      ];
    }
    const buf = createPptxBuffer(cleanTitle, slides);
    return {
      filename: `${safeBase}.pptx`,
      mimeType: 'application/vnd.openxmlformats-officedocument.presentationml.presentation',
      base64: buf.toString('base64'),
      previewText: slides.map((s, i) => `${i + 1}. ${s.title}\n${(s.bullets || []).map((b) => `  • ${b}`).join('\n')}`).join('\n\n'),
    };
  }

  if (fmt === 'xlsx') {
    const res = await aiProxyService.chatWithGemini({
      systemPrompt: 'Devuelve ÚNICAMENTE un JSON válido sin markdown con la forma: {"rows":[["Col1","Col2","Col3"],["val1",10,20]]}. Primera fila encabezados claros y entre 6 y 20 filas útiles.',
      messages: [{ role: 'user', content: `Crea una tabla Excel estructurada sobre "${cleanTitle}". Instrucciones: ${cleanInst}` }],
      reasoningMode: 'deep',
      isProfessional: true,
      language,
    });
    let rows = [];
    try {
      const match = String(res.reply || '').match(/\{[\s\S]*\}/);
      const parsed = JSON.parse(match ? match[0] : res.reply);
      if (Array.isArray(parsed.rows)) rows = parsed.rows;
    } catch {
      rows = [['Concepto', 'Detalle'], [cleanTitle, String(res.reply || '').slice(0, 300)]];
    }
    const buf = createXlsxBuffer(cleanTitle, rows);
    return {
      filename: `${safeBase}.xlsx`,
      mimeType: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
      base64: buf.toString('base64'),
      previewText: rows.slice(0, 12).map((r) => r.join(' | ')).join('\n'),
    };
  }

  // Default: DOCX (APA 7 formatted Word document)
  const res = await aiProxyService.chatWithGemini({
    systemPrompt: 'Redacta un documento profesional completo con estructura formal (títulos con ##, desarrollo riguroso, conclusiones y referencias APA 7 si aplica).',
    messages: [{ role: 'user', content: `Redacta el documento "${cleanTitle}". Instrucciones: ${cleanInst}` }],
    reasoningMode: 'deep',
    isProfessional: true,
    language,
  });
  const buf = createDocxBuffer(cleanTitle, res.reply || '');
  return {
    filename: `${safeBase}.docx`,
    mimeType: 'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
    base64: buf.toString('base64'),
    previewText: res.reply || '',
  };
}

// ─── #4 PDF / Notes → Narrated Study Audio (NotebookLM Audio Style) ───────────
async function generateStudyAudio({ title = 'Resumen de estudio', sourceText = '', attachment = null, voice = 'Aoede', language = 'es' }) {
  const prompt = `Convierte el siguiente material en un GUION DE AUDIO DE ESTUDIO (estilo podcast educativo claro y ameno de ~2 minutos, ~260 palabras, sin asteriscos ni símbolos raros, listo para ser narrado en voz alta) sobre "${title}". Explica los conceptos clave y cierra con 3 preguntas rápidas de repaso.\n\nMaterial:\n${String(sourceText || '').slice(0, 14000)}`;

  const scriptRes = await aiProxyService.chatWithGemini({
    systemPrompt: 'Eres un narrador académico brillante. Escribe texto fluido para voz natural sin markdown ni viñetas.',
    messages: [{ role: 'user', content: prompt }],
    attachment,
    reasoningMode: 'fast',
    isProfessional: true,
    language,
  });

  const script = String(scriptRes.reply || '').trim();
  const tts = await aiProxyService.synthesizeSpeech({ text: script.slice(0, 2600), voice, language });

  return {
    script,
    audioBase64: tts.audioBase64,
    mimeType: tts.mimeType || 'audio/wav',
    voice,
  };
}

// ─── #5 Real Mathematical Statistics Analyzer (CSV / Table Data) ──────────────
function computeExactCsvStats(csvText) {
  const lines = String(csvText || '').trim().split(/\r?\n/).filter((l) => l.trim().length > 0);
  if (lines.length < 2) return null;
  const sep = lines[0].includes(';') && !lines[0].includes(',') ? ';' : (lines[0].includes('\t') ? '\t' : ',');
  const headers = lines[0].split(sep).map((h) => h.trim().replace(/^"|"$/g, ''));
  const columns = headers.map((name) => ({ name, values: [] }));

  for (let i = 1; i < lines.length; i++) {
    const cells = lines[i].split(sep).map((c) => c.trim().replace(/^"|"$/g, ''));
    for (let c = 0; c < headers.length; c++) {
      const raw = (cells[c] || '').replace(',', '.');
      const v = Number(raw);
      if (raw !== '' && Number.isFinite(v)) {
        columns[c].values.push(v);
      }
    }
  }

  const numericCols = columns.filter((col) => col.values.length >= 2);
  const stats = numericCols.map((col) => {
    const n = col.values.length;
    const sorted = [...col.values].sort((a, b) => a - b);
    const sum = col.values.reduce((acc, v) => acc + v, 0);
    const mean = sum / n;
    const median = n % 2 === 1 ? sorted[(n - 1) / 2] : (sorted[n / 2 - 1] + sorted[n / 2]) / 2;
    const variance = col.values.reduce((acc, v) => acc + (v - mean) ** 2, 0) / (n - 1);
    const stdDev = Math.sqrt(variance);
    return {
      column: col.name,
      n,
      mean: Number(mean.toFixed(3)),
      median: Number(median.toFixed(3)),
      stdDev: Number(stdDev.toFixed(3)),
      min: sorted[0],
      max: sorted[n - 1],
    };
  });

  const correlations = [];
  for (let i = 0; i < numericCols.length; i++) {
    for (let j = i + 1; j < numericCols.length; j++) {
      const a = numericCols[i].values;
      const b = numericCols[j].values;
      const len = Math.min(a.length, b.length);
      if (len < 3) continue;
      const meanA = a.slice(0, len).reduce((s, v) => s + v, 0) / len;
      const meanB = b.slice(0, len).reduce((s, v) => s + v, 0) / len;
      let num = 0;
      let denA = 0;
      let denB = 0;
      for (let k = 0; k < len; k++) {
        const da = a[k] - meanA;
        const db = b[k] - meanB;
        num += da * db;
        denA += da * da;
        denB += db * db;
      }
      const denom = Math.sqrt(denA * denB);
      if (denom > 0) {
        correlations.push({
          pair: `${numericCols[i].name} ↔ ${numericCols[j].name}`,
          r: Number((num / denom).toFixed(3)),
          n: len,
        });
      }
    }
  }

  return { rowCount: lines.length - 1, stats, correlations };
}

async function analyzeStatisticalData({ csvText = '', contextNote = '', language = 'es' }) {
  const computed = computeExactCsvStats(csvText);
  if (!computed || computed.stats.length === 0) {
    throw Object.assign(new Error('Envía una tabla CSV con al menos 1 columna numérica y 2 filas de datos.'), { statusCode: 400 });
  }

  const prompt = `Redacta un ANÁLISIS ESTADÍSTICO PROFESIONAL EN FORMATO APA 7 usando ÚNICAMENTE estos resultados calculados exactamente (no modifiques ningún número):
Contexto: ${contextNote || 'Análisis cuantitativo de datos'}
Filas analizadas: ${computed.rowCount}
Estadísticos descriptivos: ${JSON.stringify(computed.stats)}
Correlaciones de Pearson: ${JSON.stringify(computed.correlations)}

Entrega: 1) Interpretación de descriptivos (M, DE, Mdn, rango), 2) Interpretación de correlaciones relevantes, 3) Conclusiones prácticas y limitaciones.`;

  const res = await aiProxyService.chatWithGemini({
    systemPrompt: 'Eres un metodólogo y estadístico senior experto en redacción de resultados APA 7.',
    messages: [{ role: 'user', content: prompt }],
    reasoningMode: 'deep',
    isProfessional: true,
    language,
  });

  return {
    computed,
    narrative: res.reply,
  };
}

module.exports = {
  runDeepResearch,
  runProjectDocumentsChat,
  generateOfficeDocument,
  generateStudyAudio,
  analyzeStatisticalData,
  computeExactCsvStats,
  createDocxBuffer,
  createXlsxBuffer,
  createPptxBuffer,
};
