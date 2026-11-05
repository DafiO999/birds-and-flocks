import fs from 'node:fs';
import zlib from 'node:zlib';

function crc32(data) {
  let crc = -1;
  for (const byte of data) {
    crc ^= byte;
    for (let i = 0; i < 8; i++) crc = (crc >>> 1) ^ (crc & 1 ? 0xedb88320 : 0);
  }
  return (crc ^ -1) >>> 0;
}
function chunk(type, data) {
  const result = Buffer.alloc(data.length + 12);
  result.writeUInt32BE(data.length); result.write(type, 4); data.copy(result, 8);
  result.writeUInt32BE(crc32(result.subarray(4, -4)), result.length - 4);
  return result;
}
export function png(width, height, pixel) {
  const header = Buffer.alloc(13);
  header.writeUInt32BE(width); header.writeUInt32BE(height, 4); header[8] = 8; header[9] = 6;
  const stride = 1 + width * 4, raw = Buffer.alloc(stride * height);
  for (let y = 0; y < height; y++) for (let x = 0; x < width; x++) raw.set(pixel(x, y), y * stride + 1 + x * 4);
  return Buffer.concat([Buffer.from([137,80,78,71,13,10,26,10]), chunk('IHDR', header),
    chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]);
}
export function readNativeTile(file) {
  const bytes = fs.readFileSync(file);
  if (bytes.readUInt32BE(16) !== 16 || bytes.readUInt32BE(20) !== 16 || bytes[24] !== 8
      || ![2,6].includes(bytes[25]) || bytes[28] !== 0) throw new Error('Expected native RGB/RGBA 16x16 art');
  const channels = bytes[25] === 6 ? 4 : 3, stride = 16 * channels, chunks = [];
  for (let offset = 8; offset < bytes.length;) {
    const size = bytes.readUInt32BE(offset);
    if (bytes.toString('ascii', offset + 4, offset + 8) === 'IDAT') chunks.push(bytes.subarray(offset + 8, offset + 8 + size));
    offset += size + 12;
  }
  const scan = zlib.inflateSync(Buffer.concat(chunks)), raw = Buffer.alloc(stride * 16);
  const paeth = (a, b, c) => {
    const p = a + b - c, da = Math.abs(p-a), db = Math.abs(p-b), dc = Math.abs(p-c);
    return da <= db && da <= dc ? a : db <= dc ? b : c;
  };
  for (let y = 0; y < 16; y++) for (let x = 0; x < stride; x++) {
    const index = y * stride + x, filter = scan[y * (stride + 1)];
    if (filter > 4) throw new Error('Invalid PNG filter');
    const a = x >= channels ? raw[index-channels] : 0, b = y ? raw[index-stride] : 0;
    const c = y && x >= channels ? raw[index-stride-channels] : 0;
    raw[index] = (scan[y * (stride + 1) + x + 1] + [0,a,b,Math.floor((a+b)/2),paeth(a,b,c)][filter]) & 255;
  }
  return (x,y) => [...raw.subarray((y*16+x)*channels,(y*16+x)*channels+3),255];
}
