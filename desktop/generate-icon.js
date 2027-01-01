'use strict';

const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

// Generates a crisp 256x256 pure black & white Nexus Psi (Ψ) PNG + ICO without external dependencies
const SIZE = 256;

function createCrcTable() {
  const table = new Uint32Array(256);
  for (let n = 0; n < 256; n++) {
    let c = n;
    for (let k = 0; k < 8; k++) {
      c = (c & 1) ? (0xedb88320 ^ (c >>> 1)) : (c >>> 1);
    }
    table[n] = c >>> 0;
  }
  return table;
}
const CRC_TABLE = createCrcTable();

function crc32(buf) {
  let c = 0xffffffff;
  for (let i = 0; i < buf.length; i++) {
    c = CRC_TABLE[(c ^ buf[i]) & 0xff] ^ (c >>> 8);
  }
  return (c ^ 0xffffffff) >>> 0;
}

function pngChunk(type, data) {
  const len = Buffer.alloc(4);
  len.writeUInt32BE(data.length, 0);
  const typeBuf = Buffer.from(type, 'ascii');
  const crcBuf = Buffer.alloc(4);
  crcBuf.writeUInt32BE(crc32(Buffer.concat([typeBuf, data])), 0);
  return Buffer.concat([len, typeBuf, data, crcBuf]);
}

function buildPng(rgba, width, height) {
  const raw = Buffer.alloc((width * 4 + 1) * height);
  for (let y = 0; y < height; y++) {
    const rowStart = y * (width * 4 + 1);
    raw[rowStart] = 0; // filter none
    rgba.copy(raw, rowStart + 1, y * width * 4, (y + 1) * width * 4);
  }
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(width, 0);
  ihdr.writeUInt32BE(height, 4);
  ihdr[8] = 8; // bit depth
  ihdr[9] = 6; // RGBA
  ihdr[10] = 0;
  ihdr[11] = 0;
  ihdr[12] = 0;

  const compressed = zlib.deflateSync(raw, { level: 9 });
  return Buffer.concat([
    Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]),
    pngChunk('IHDR', ihdr),
    pngChunk('IDAT', compressed),
    pngChunk('IEND', Buffer.alloc(0)),
  ]);
}

function distToSegment(px, py, x1, y1, x2, y2) {
  const dx = x2 - x1;
  const dy = y2 - y1;
  const lenSq = dx * dx + dy * dy;
  if (lenSq === 0) return Math.hypot(px - x1, py - y1);
  let t = ((px - x1) * dx + (py - y1) * dy) / lenSq;
  t = Math.max(0, Math.min(1, t));
  return Math.hypot(px - (x1 + t * dx), py - (y1 + t * dy));
}

function renderIcon() {
  const rgba = Buffer.alloc(SIZE * SIZE * 4);
  const cx = SIZE / 2;
  const cy = SIZE / 2;
  const cornerR = 54;

  for (let y = 0; y < SIZE; y++) {
    for (let x = 0; x < SIZE; x++) {
      const idx = (y * SIZE + x) * 4;
      // Rounded square mask
      const qx = Math.abs(x - cx) - (SIZE / 2 - cornerR - 4);
      const qy = Math.abs(y - cy) - (SIZE / 2 - cornerR - 4);
      const sdRound = Math.hypot(Math.max(qx, 0), Math.max(qy, 0)) + Math.min(Math.max(qx, qy), 0) - cornerR;

      if (sdRound > 1.5) {
        rgba[idx] = 0; rgba[idx + 1] = 0; rgba[idx + 2] = 0; rgba[idx + 3] = 0;
        continue;
      }

      const alphaMask = Math.max(0, Math.min(1, 0.5 - sdRound));
      // Subtle border
      let lum = 10;
      if (sdRound > -3.5) {
        lum = 52;
      }

      // Draw crisp monochrome Psi (Ψ) symbol
      const stemDist = distToSegment(x, y, cx, 56, cx, 200);
      const topSerif = distToSegment(x, y, cx - 14, 56, cx + 14, 56);
      const botSerif = distToSegment(x, y, cx - 18, 200, cx + 18, 200);

      // U-shaped arms of Ψ (lower half of an ellipse centered at cx, 108)
      const rx = 54;
      const ry = 46;
      const ex = (x - cx) / rx;
      const ey = (y - 104) / ry;
      let armDist = 999;
      if (y >= 88 && y <= 162) {
        const radial = Math.abs(Math.hypot(ex, ey) - 1) * ((rx + ry) / 2);
        if (y >= 104) {
          armDist = Math.min(armDist, radial);
        }
      }
      // Vertical upper tips of the arms
      armDist = Math.min(
        armDist,
        distToSegment(x, y, cx - rx, 80, cx - rx, 106),
        distToSegment(x, y, cx + rx, 80, cx + rx, 106),
        distToSegment(x, y, cx - rx - 10, 80, cx - rx + 8, 80),
        distToSegment(x, y, cx + rx - 8, 80, cx + rx + 10, 80)
      );

      const glyphDist = Math.min(stemDist, armDist, topSerif, botSerif);
      const strokeHalf = 7.5;
      const glyphCov = Math.max(0, Math.min(1, (strokeHalf + 1.0 - glyphDist) / 2.0));

      const finalLum = Math.round(lum * (1 - glyphCov) + 255 * glyphCov);
      rgba[idx] = finalLum;
      rgba[idx + 1] = finalLum;
      rgba[idx + 2] = finalLum;
      rgba[idx + 3] = Math.round(alphaMask * 255);
    }
  }

  return buildPng(rgba, SIZE, SIZE);
}

function wrapPngAsIco(pngBuf) {
  const header = Buffer.alloc(6);
  header.writeUInt16LE(0, 0); // reserved
  header.writeUInt16LE(1, 2); // ICO type
  header.writeUInt16LE(1, 4); // 1 image

  const entry = Buffer.alloc(16);
  entry[0] = 0; // 256px width
  entry[1] = 0; // 256px height
  entry[2] = 0; // color palette
  entry[3] = 0; // reserved
  entry.writeUInt16LE(1, 4); // color planes
  entry.writeUInt16LE(32, 6); // bpp
  entry.writeUInt32LE(pngBuf.length, 8); // size
  entry.writeUInt32LE(22, 12); // offset (6 + 16)

  return Buffer.concat([header, entry, pngBuf]);
}

const assetsDir = path.join(__dirname, 'assets');
fs.mkdirSync(assetsDir, { recursive: true });
const png = renderIcon();
const ico = wrapPngAsIco(png);
fs.writeFileSync(path.join(assetsDir, 'icon.png'), png);
fs.writeFileSync(path.join(assetsDir, 'icon.ico'), ico);
console.log(`Generated Nexus icon: icon.png (${png.length} B), icon.ico (${ico.length} B)`);
