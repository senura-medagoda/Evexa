import QRCode from 'qrcode';
import { describe, expect, it } from 'vitest';
import { decodeQr } from './qr-scan.util';

/** Draws a QR code into RGBA pixels, the same format a camera frame has. */
function render(text: string, scale = 6, quiet = 4): { data: Uint8ClampedArray; size: number } {
  const qr = QRCode.create(text, { errorCorrectionLevel: 'M' });
  const modules = qr.modules.size;
  const size = (modules + quiet * 2) * scale;
  const data = new Uint8ClampedArray(size * size * 4).fill(255);
  for (let y = 0; y < size; y++) {
    for (let x = 0; x < size; x++) {
      const mx = Math.floor(x / scale) - quiet;
      const my = Math.floor(y / scale) - quiet;
      const dark = mx >= 0 && my >= 0 && mx < modules && my < modules && qr.modules.get(mx, my) === 1;
      const i = (y * size + x) * 4;
      const value = dark ? 0 : 255;
      data[i] = value;
      data[i + 1] = value;
      data[i + 2] = value;
      data[i + 3] = 255;
    }
  }
  return { data, size };
}

describe('decodeQr', () => {
  it('reads the text of a QR code in a camera frame', () => {
    const { data, size } = render('EVX-7f3a9c21-TICKET');
    expect(decodeQr(data, size, size)).toBe('EVX-7f3a9c21-TICKET');
  });

  it('returns null when there is no QR code in the frame', () => {
    const blank = new Uint8ClampedArray(200 * 200 * 4).fill(255);
    expect(decodeQr(blank, 200, 200)).toBeNull();
  });
});
