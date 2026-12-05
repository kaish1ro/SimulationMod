export function decode(bytes) {
  let cursor = 0;
  function number(size, method) {
    const result = bytes[method](cursor);
    cursor += size;
    return result;
  }
  const byte = () => number(1, 'readUInt8');
  const int = () => number(4, 'readInt32BE');
  function string() {
    const size = number(2, 'readUInt16BE');
    const result = bytes.toString('utf8', cursor, cursor + size);
    cursor += size;
    return result;
  }
  function read(type) {
    if (type === 1) return number(1, 'readInt8');
    if (type === 2) return number(2, 'readInt16BE');
    if (type === 3) return int();
    if (type === 4) return number(8, 'readBigInt64BE');
    if (type === 5) return number(4, 'readFloatBE');
    if (type === 6) return number(8, 'readDoubleBE');
    if (type === 7) { const size = int(); cursor += size; return null; }
    if (type === 8) return string();
    if (type === 9) {
      const subtype = byte();
      return Array.from({ length: int() }, () => read(subtype));
    }
    if (type === 10) {
      const compound = Object.create(null);
      for (let child = byte(); child !== 0; child = byte()) compound[string()] = read(child);
      return compound;
    }
    if (type === 11) return Array.from({ length: int() }, int);
    if (type === 12) return Array.from({ length: int() }, () => number(8, 'readBigUInt64BE'));
    throw new Error(`Invalid NBT tag ${type}`);
  }
  const root = byte();
  string();
  return read(root);
}
