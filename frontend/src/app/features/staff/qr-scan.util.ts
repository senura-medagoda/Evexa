import jsQR from 'jsqr';

/** Looks for a QR code in one camera frame (RGBA pixels) and returns its text, or null. */
export function decodeQr(pixels: Uint8ClampedArray, width: number, height: number): string | null {
  const result = jsQR(pixels, width, height, { inversionAttempts: 'dontInvert' });
  return result === null ? null : result.data;
}
