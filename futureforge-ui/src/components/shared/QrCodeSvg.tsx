import { useMemo } from 'react';

/**
 * Self-contained, zero-dependency ISO/IEC 18004 QR Code SVG generator.
 * Supports Byte mode, ECC Level L, Versions 1–6 (up to 134 UTF-8 bytes) —
 * covers FutureForge verification URLs completely offline with crisp vector output.
 */

const GF_EXP = new Uint8Array(512);
const GF_LOG = new Uint8Array(256);
(() => {
  let x = 1;
  for (let i = 0; i < 255; i++) {
    GF_EXP[i] = x;
    GF_LOG[x] = i;
    x <<= 1;
    if (x & 0x100) x ^= 0x11d;
  }
  for (let i = 255; i < 512; i++) GF_EXP[i] = GF_EXP[i - 255];
})();

function gfMul(a: number, b: number): number {
  if (a === 0 || b === 0) return 0;
  return GF_EXP[GF_LOG[a] + GF_LOG[b]];
}

function rsGenerator(degree: number): number[] {
  let poly = [1];
  for (let i = 0; i < degree; i++) {
    const next = new Array<number>(poly.length + 1).fill(0);
    for (let j = 0; j < poly.length; j++) {
      next[j] ^= poly[j];
      next[j + 1] ^= gfMul(poly[j], GF_EXP[i]);
    }
    poly = next;
  }
  return poly;
}

function rsRemainder(data: number[], ecLen: number): number[] {
  const gen = rsGenerator(ecLen);
  const res = new Array<number>(ecLen).fill(0);
  for (const b of data) {
    const factor = b ^ res[0];
    res.shift();
    res.push(0);
    for (let i = 0; i < ecLen; i++) {
      res[i] ^= gfMul(gen[i + 1], factor);
    }
  }
  return res;
}

interface VersionSpec {
  version: number;
  size: number;
  dataCodewords: number;
  ecCodewords: number;
  alignment: number[];
}

// ECC Level L (single block for versions 1-5; version 6 uses 2 blocks handled below)
const VERSIONS: VersionSpec[] = [
  { version: 1, size: 21, dataCodewords: 19, ecCodewords: 7, alignment: [] },
  { version: 2, size: 25, dataCodewords: 34, ecCodewords: 10, alignment: [6, 18] },
  { version: 3, size: 29, dataCodewords: 55, ecCodewords: 15, alignment: [6, 22] },
  { version: 4, size: 33, dataCodewords: 80, ecCodewords: 20, alignment: [6, 26] },
  { version: 5, size: 37, dataCodewords: 108, ecCodewords: 26, alignment: [6, 30] },
  { version: 6, size: 41, dataCodewords: 136, ecCodewords: 36, alignment: [6, 34] },
];

function computeFormatBits(mask: number): number {
  // ECC level L = 01
  const data = (0b01 << 3) | mask;
  let rem = data << 10;
  for (let i = 4; i >= 0; i--) {
    if ((rem >>> (i + 10)) & 1) rem ^= 0x537 << i;
  }
  return ((data << 10) | rem) ^ 0x5412;
}

function encodeQrMatrix(text: string): boolean[][] {
  const bytes = Array.from(new TextEncoder().encode(text));
  const spec = VERSIONS.find((v) => bytes.length <= v.dataCodewords - 2) ?? VERSIONS[VERSIONS.length - 1];
  const clamped = bytes.slice(0, spec.dataCodewords - 2);

  const bits: number[] = [];
  const pushBits = (val: number, len: number) => {
    for (let i = len - 1; i >= 0; i--) bits.push((val >>> i) & 1);
  };
  pushBits(0b0100, 4); // Byte mode
  pushBits(clamped.length, 8);
  for (const b of clamped) pushBits(b, 8);
  const maxBits = spec.dataCodewords * 8;
  pushBits(0, Math.min(4, maxBits - bits.length));
  while (bits.length % 8 !== 0) bits.push(0);

  const codewords: number[] = [];
  for (let i = 0; i < bits.length; i += 8) {
    let val = 0;
    for (let j = 0; j < 8; j++) val = (val << 1) | bits[i + j];
    codewords.push(val);
  }
  let padIdx = 0;
  while (codewords.length < spec.dataCodewords) {
    codewords.push(padIdx % 2 === 0 ? 0xec : 0x11);
    padIdx++;
  }

  let finalCodewords: number[];
  if (spec.version === 6) {
    // Version 6-L has 2 blocks of 68 data + 18 EC codewords interleaved
    const b1 = codewords.slice(0, 68);
    const b2 = codewords.slice(68, 136);
    const e1 = rsRemainder(b1, 18);
    const e2 = rsRemainder(b2, 18);
    finalCodewords = [];
    for (let i = 0; i < 68; i++) finalCodewords.push(b1[i], b2[i]);
    for (let i = 0; i < 18; i++) finalCodewords.push(e1[i], e2[i]);
  } else {
    finalCodewords = [...codewords, ...rsRemainder(codewords, spec.ecCodewords)];
  }

  const size = spec.size;
  const grid: boolean[][] = Array.from({ length: size }, () => Array(size).fill(false));
  const reserved: boolean[][] = Array.from({ length: size }, () => Array(size).fill(false));

  const setModule = (r: number, c: number, dark: boolean, lock = true) => {
    if (r < 0 || c < 0 || r >= size || c >= size) return;
    grid[r][c] = dark;
    if (lock) reserved[r][c] = true;
  };

  const drawFinder = (r0: number, c0: number) => {
    for (let r = -1; r <= 7; r++) {
      for (let c = -1; c <= 7; c++) {
        const inside = r >= 0 && r <= 6 && c >= 0 && c <= 6;
        const border = inside && (r === 0 || r === 6 || c === 0 || c === 6);
        const center = inside && r >= 2 && r <= 4 && c >= 2 && c <= 4;
        setModule(r0 + r, c0 + c, border || center, true);
      }
    }
  };
  drawFinder(0, 0);
  drawFinder(0, size - 7);
  drawFinder(size - 7, 0);

  // Timing patterns
  for (let i = 8; i < size - 8; i++) {
    setModule(6, i, i % 2 === 0, true);
    setModule(i, 6, i % 2 === 0, true);
  }

  // Alignment patterns
  if (spec.alignment.length >= 2) {
    const pos = spec.alignment;
    for (const r0 of pos) {
      for (const c0 of pos) {
        if (reserved[r0][c0]) continue;
        for (let r = -2; r <= 2; r++) {
          for (let c = -2; c <= 2; c++) {
            const dark = Math.max(Math.abs(r), Math.abs(c)) !== 1;
            setModule(r0 + r, c0 + c, dark, true);
          }
        }
      }
    }
  }

  // Reserve format info areas & dark module
  for (let i = 0; i < 9; i++) {
    if (!reserved[8][i]) setModule(8, i, false, true);
    if (!reserved[i][8]) setModule(i, 8, false, true);
  }
  for (let i = 0; i < 8; i++) {
    setModule(8, size - 1 - i, false, true);
    setModule(size - 1 - i, 8, false, true);
  }
  setModule(size - 8, 8, true, true);

  // Place data bits (zigzag right-to-left)
  const dataBits: number[] = [];
  for (const cw of finalCodewords) {
    for (let i = 7; i >= 0; i--) dataBits.push((cw >>> i) & 1);
  }
  let bitIdx = 0;
  let upward = true;
  for (let col = size - 1; col > 0; col -= 2) {
    if (col === 6) col--;
    for (let step = 0; step < size; step++) {
      const r = upward ? size - 1 - step : step;
      for (let dc = 0; dc < 2; dc++) {
        const c = col - dc;
        if (reserved[r][c]) continue;
        const bit = bitIdx < dataBits.length ? dataBits[bitIdx++] : 0;
        // Mask pattern 0: (r + c) % 2 == 0
        grid[r][c] = (bit ^ ((r + c) % 2 === 0 ? 1 : 0)) === 1;
      }
    }
    upward = !upward;
  }

  // Write format info (mask 0, ECC L)
  const fmt = computeFormatBits(0);
  const fmtBit = (idx: number) => ((fmt >>> idx) & 1) === 1;
  for (let i = 0; i <= 5; i++) setModule(8, i, fmtBit(14 - i), true);
  setModule(8, 7, fmtBit(8), true);
  setModule(8, 8, fmtBit(7), true);
  setModule(7, 8, fmtBit(6), true);
  for (let i = 0; i <= 5; i++) setModule(5 - i, 8, fmtBit(5 - i), true);

  for (let i = 0; i <= 7; i++) setModule(size - 1 - i, 8, fmtBit(14 - i), true);
  for (let i = 0; i <= 7; i++) setModule(8, size - 8 + i, fmtBit(7 - i), true);

  return grid;
}

export function QrCodeSvg({
  value,
  size = 132,
  className,
}: {
  value: string;
  size?: number;
  className?: string;
}) {
  const matrix = useMemo(() => encodeQrMatrix(value || 'https://futureforge.ai'), [value]);
  const quiet = 3;
  const dim = matrix.length + quiet * 2;

  return (
    <svg
      role="img"
      aria-label={`QR code linking to ${value}`}
      width={size}
      height={size}
      viewBox={`0 0 ${dim} ${dim}`}
      className={className}
      shapeRendering="crispEdges"
    >
      <rect width={dim} height={dim} fill="#ffffff" />
      {matrix.map((row, r) =>
        row.map((dark, c) =>
          dark ? (
            <rect key={`${r}-${c}`} x={c + quiet} y={r + quiet} width={1} height={1} fill="#0f172a" />
          ) : null
        )
      )}
    </svg>
  );
}
