// 36^25 > 2^128. Preserve every UUID bit, including leading zeroes.
export function bankMemo(id: string) {
  return BigInt('0x' + id.replace(/-/g, '')).toString(36).toUpperCase().padStart(25, '0');
}

export function bookingFromMemo(input: string) {
  if (!/^[a-z0-9]{25}$/i.test(input)) return null;
  let value = 0n;
  for (const digit of input) value = value * 36n + BigInt(parseInt(digit, 36));
  const hex = value.toString(16).padStart(32, '0');
  if (hex.length !== 32) return null;
  return hex.replace(/^(.{8})(.{4})(.{4})(.{4})(.{12})$/, '$1-$2-$3-$4-$5');
}
