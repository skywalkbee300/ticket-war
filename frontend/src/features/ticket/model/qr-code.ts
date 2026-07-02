const TOTAL_CODEWORDS_BY_VERSION = [
  0, 26, 44, 70, 100, 134, 172, 196, 242, 292, 346, 404, 466, 532, 581, 655,
  733, 815, 901, 991, 1085, 1156, 1258, 1364, 1474, 1588, 1706, 1828, 1921,
  2051, 2185, 2323, 2465, 2611, 2765, 2927, 3057, 3283, 3517, 3669, 3917,
];

const ECC_CODEWORDS_PER_BLOCK_LOW = [
  0, 7, 10, 15, 20, 26, 18, 20, 24, 30, 18, 20, 24, 26, 30, 22, 24, 28, 30,
  28, 28, 28, 28, 30, 30, 26, 28, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30,
  30, 30, 30, 30,
];

const NUM_ERROR_CORRECTION_BLOCKS_LOW = [
  0, 1, 1, 1, 1, 1, 2, 2, 2, 2, 4, 4, 4, 4, 4, 6, 6, 6, 6, 7, 8, 8, 9, 9,
  10, 12, 12, 12, 13, 14, 15, 16, 17, 18, 19, 19, 20, 21, 22, 24, 25,
];

const PAD_BYTES = [0xec, 0x11];
const FORMAT_ECC_LOW = 1;
const FIXED_MASK = 0;

export interface QrCodeMatrix {
  size: number;
  modules: boolean[][];
}

const GF_EXP = new Array<number>(512).fill(0);
const GF_LOG = new Array<number>(256).fill(0);

let gfValue = 1;
for (let i = 0; i < 255; i += 1) {
  GF_EXP[i] = gfValue;
  GF_LOG[gfValue] = i;
  gfValue <<= 1;
  if (gfValue >= 0x100) {
    gfValue ^= 0x11d;
  }
}
for (let i = 255; i < GF_EXP.length; i += 1) {
  GF_EXP[i] = GF_EXP[i - 255];
}

export function createQrCodeMatrix(value: string): QrCodeMatrix {
  const data = new TextEncoder().encode(value);
  const version = selectVersion(data.length);
  const dataCodewords = encodeDataCodewords(data, version);
  const codewords = addErrorCorrectionAndInterleave(dataCodewords, version);
  return drawQrCode(codewords, version);
}

export function createQrCodeSvgPath(matrix: QrCodeMatrix, margin = 4): string {
  const commands: string[] = [];
  for (let y = 0; y < matrix.size; y += 1) {
    for (let x = 0; x < matrix.size; x += 1) {
      if (matrix.modules[y][x]) {
        commands.push(`M${x + margin} ${y + margin}h1v1h-1z`);
      }
    }
  }
  return commands.join("");
}

function selectVersion(byteLength: number): number {
  for (let version = 1; version <= 40; version += 1) {
    const charCountBits = version <= 9 ? 8 : 16;
    const requiredBits = 4 + charCountBits + byteLength * 8;
    if (requiredBits <= getNumDataCodewords(version) * 8) {
      return version;
    }
  }
  throw new Error("QR token is too long to encode");
}

function encodeDataCodewords(data: Uint8Array, version: number): number[] {
  const bitBuffer: number[] = [];
  appendBits(bitBuffer, 0x4, 4);
  appendBits(bitBuffer, data.length, version <= 9 ? 8 : 16);
  data.forEach((byte) => appendBits(bitBuffer, byte, 8));

  const capacityBits = getNumDataCodewords(version) * 8;
  appendBits(bitBuffer, 0, Math.min(4, capacityBits - bitBuffer.length));
  while (bitBuffer.length % 8 !== 0) {
    bitBuffer.push(0);
  }

  const result: number[] = [];
  for (let i = 0; i < bitBuffer.length; i += 8) {
    let byte = 0;
    for (let j = 0; j < 8; j += 1) {
      byte = (byte << 1) | bitBuffer[i + j];
    }
    result.push(byte);
  }

  let padIndex = 0;
  while (result.length < getNumDataCodewords(version)) {
    result.push(PAD_BYTES[padIndex % PAD_BYTES.length]);
    padIndex += 1;
  }
  return result;
}

function addErrorCorrectionAndInterleave(dataCodewords: number[], version: number): number[] {
  const numBlocks = NUM_ERROR_CORRECTION_BLOCKS_LOW[version];
  const blockEccLen = ECC_CODEWORDS_PER_BLOCK_LOW[version];
  const rawCodewords = TOTAL_CODEWORDS_BY_VERSION[version];
  const numShortBlocks = numBlocks - (rawCodewords % numBlocks);
  const shortBlockLen = Math.floor(rawCodewords / numBlocks);
  const rsDivisor = reedSolomonComputeDivisor(blockEccLen);
  const blocks: number[][] = [];
  let dataOffset = 0;

  for (let blockIndex = 0; blockIndex < numBlocks; blockIndex += 1) {
    const dataLength = shortBlockLen - blockEccLen + (blockIndex < numShortBlocks ? 0 : 1);
    const dataBlock = dataCodewords.slice(dataOffset, dataOffset + dataLength);
    dataOffset += dataLength;
    const eccBlock = reedSolomonComputeRemainder(dataBlock, rsDivisor);
    if (blockIndex < numShortBlocks) {
      dataBlock.push(0);
    }
    blocks.push([...dataBlock, ...eccBlock]);
  }

  const result: number[] = [];
  for (let i = 0; i < blocks[0].length; i += 1) {
    blocks.forEach((block, blockIndex) => {
      if (i !== shortBlockLen - blockEccLen || blockIndex >= numShortBlocks) {
        result.push(block[i]);
      }
    });
  }
  return result;
}

function drawQrCode(codewords: number[], version: number): QrCodeMatrix {
  const size = version * 4 + 17;
  const modules = createGrid(size, false);
  const isFunction = createGrid(size, false);

  const setFunctionModule = (x: number, y: number, dark: boolean) => {
    modules[y][x] = dark;
    isFunction[y][x] = true;
  };

  drawFunctionPatterns(version, modules, isFunction, setFunctionModule);
  drawCodewords(codewords, modules, isFunction);
  drawFormatBits(modules, setFunctionModule, FIXED_MASK);

  return { size, modules };
}

function drawFunctionPatterns(
  version: number,
  modules: boolean[][],
  isFunction: boolean[][],
  setFunctionModule: (x: number, y: number, dark: boolean) => void
) {
  const size = modules.length;
  drawFinderPattern(3, 3, size, setFunctionModule);
  drawFinderPattern(size - 4, 3, size, setFunctionModule);
  drawFinderPattern(3, size - 4, size, setFunctionModule);

  for (let i = 0; i < size; i += 1) {
    if (!isFunction[6][i]) {
      setFunctionModule(i, 6, i % 2 === 0);
    }
    if (!isFunction[i][6]) {
      setFunctionModule(6, i, i % 2 === 0);
    }
  }

  const alignmentPositions = getAlignmentPatternPositions(version);
  alignmentPositions.forEach((x) => {
    alignmentPositions.forEach((y) => {
      if (!isFunction[y][x]) {
        drawAlignmentPattern(x, y, setFunctionModule);
      }
    });
  });

  drawFormatBits(modules, setFunctionModule, FIXED_MASK);
  drawVersionBits(version, setFunctionModule);
}

function drawFinderPattern(
  centerX: number,
  centerY: number,
  size: number,
  setFunctionModule: (x: number, y: number, dark: boolean) => void
) {
  for (let dy = -4; dy <= 4; dy += 1) {
    for (let dx = -4; dx <= 4; dx += 1) {
      const x = centerX + dx;
      const y = centerY + dy;
      if (x < 0 || x >= size || y < 0 || y >= size) {
        continue;
      }
      const distance = Math.max(Math.abs(dx), Math.abs(dy));
      setFunctionModule(x, y, distance !== 2 && distance !== 4);
    }
  }
}

function drawAlignmentPattern(
  centerX: number,
  centerY: number,
  setFunctionModule: (x: number, y: number, dark: boolean) => void
) {
  for (let dy = -2; dy <= 2; dy += 1) {
    for (let dx = -2; dx <= 2; dx += 1) {
      setFunctionModule(
        centerX + dx,
        centerY + dy,
        Math.max(Math.abs(dx), Math.abs(dy)) !== 1
      );
    }
  }
}

function drawFormatBits(
  modules: boolean[][],
  setFunctionModule: (x: number, y: number, dark: boolean) => void,
  mask: number
) {
  const size = modules.length;
  const bits = getFormatBits(mask);

  for (let i = 0; i <= 5; i += 1) {
    setFunctionModule(8, i, getBit(bits, i));
  }
  setFunctionModule(8, 7, getBit(bits, 6));
  setFunctionModule(8, 8, getBit(bits, 7));
  setFunctionModule(7, 8, getBit(bits, 8));
  for (let i = 9; i < 15; i += 1) {
    setFunctionModule(14 - i, 8, getBit(bits, i));
  }
  for (let i = 0; i < 8; i += 1) {
    setFunctionModule(size - 1 - i, 8, getBit(bits, i));
  }
  for (let i = 8; i < 15; i += 1) {
    setFunctionModule(8, size - 15 + i, getBit(bits, i));
  }
  setFunctionModule(8, size - 8, true);
}

function drawVersionBits(
  version: number,
  setFunctionModule: (x: number, y: number, dark: boolean) => void
) {
  if (version < 7) {
    return;
  }

  let remainder = version;
  for (let i = 0; i < 12; i += 1) {
    remainder = (remainder << 1) ^ ((remainder >>> 11) * 0x1f25);
  }
  const bits = (version << 12) | remainder;
  const size = version * 4 + 17;
  for (let i = 0; i < 18; i += 1) {
    const dark = getBit(bits, i);
    const x = size - 11 + (i % 3);
    const y = Math.floor(i / 3);
    setFunctionModule(x, y, dark);
    setFunctionModule(y, x, dark);
  }
}

function drawCodewords(codewords: number[], modules: boolean[][], isFunction: boolean[][]) {
  const size = modules.length;
  let bitIndex = 0;

  for (let right = size - 1; right >= 1; right -= 2) {
    if (right === 6) {
      right -= 1;
    }
    for (let vertical = 0; vertical < size; vertical += 1) {
      const y = ((right + 1) & 2) === 0 ? size - 1 - vertical : vertical;
      for (let j = 0; j < 2; j += 1) {
        const x = right - j;
        if (isFunction[y][x]) {
          continue;
        }
        const byte = codewords[Math.floor(bitIndex / 8)] ?? 0;
        const dark = getBit(byte, 7 - (bitIndex % 8));
        modules[y][x] = shouldApplyMask(x, y) ? !dark : dark;
        bitIndex += 1;
      }
    }
  }
}

function getAlignmentPatternPositions(version: number): number[] {
  if (version === 1) {
    return [];
  }
  const size = version * 4 + 17;
  const numAlign = Math.floor(version / 7) + 2;
  const step =
    version === 32 ? 26 : Math.ceil((version * 4 + 4) / (numAlign * 2 - 2)) * 2;
  const result = [6];
  for (let position = size - 7; result.length < numAlign; position -= step) {
    result.splice(1, 0, position);
  }
  return result;
}

function getFormatBits(mask: number): number {
  const data = (FORMAT_ECC_LOW << 3) | mask;
  let remainder = data;
  for (let i = 0; i < 10; i += 1) {
    remainder = (remainder << 1) ^ ((remainder >>> 9) * 0x537);
  }
  return ((data << 10) | remainder) ^ 0x5412;
}

function shouldApplyMask(x: number, y: number): boolean {
  return (x + y) % 2 === 0;
}

function getNumDataCodewords(version: number): number {
  return (
    TOTAL_CODEWORDS_BY_VERSION[version]
    - ECC_CODEWORDS_PER_BLOCK_LOW[version] * NUM_ERROR_CORRECTION_BLOCKS_LOW[version]
  );
}

function appendBits(buffer: number[], value: number, length: number) {
  for (let i = length - 1; i >= 0; i -= 1) {
    buffer.push((value >>> i) & 1);
  }
}

function getBit(value: number, index: number): boolean {
  return ((value >>> index) & 1) !== 0;
}

function createGrid(size: number, value: boolean): boolean[][] {
  return Array.from({ length: size }, () => Array<boolean>(size).fill(value));
}

function reedSolomonComputeDivisor(degree: number): number[] {
  const result = Array<number>(degree).fill(0);
  result[degree - 1] = 1;
  let root = 1;

  for (let i = 0; i < degree; i += 1) {
    for (let j = 0; j < degree; j += 1) {
      result[j] = reedSolomonMultiply(result[j], root);
      if (j + 1 < degree) {
        result[j] ^= result[j + 1];
      }
    }
    root = reedSolomonMultiply(root, 0x02);
  }
  return result;
}

function reedSolomonComputeRemainder(data: number[], divisor: number[]): number[] {
  const result = Array<number>(divisor.length).fill(0);
  data.forEach((byte) => {
    const factor = byte ^ result.shift()!;
    result.push(0);
    divisor.forEach((coefficient, index) => {
      result[index] ^= reedSolomonMultiply(coefficient, factor);
    });
  });
  return result;
}

function reedSolomonMultiply(x: number, y: number): number {
  if (x === 0 || y === 0) {
    return 0;
  }
  return GF_EXP[GF_LOG[x] + GF_LOG[y]];
}
