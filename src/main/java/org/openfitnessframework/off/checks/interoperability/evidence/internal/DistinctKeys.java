package org.openfitnessframework.off.checks.interoperability.evidence.internal;

/**
 * Counts distinct keys by a 64-bit hash, eight bytes each, so that the number of groups left out
 * stays known without keeping them. Open addressing; 0 is stored separately.
 */
final class DistinctKeys {
  private long[] table = new long[16];
  private int size;
  private boolean zero;

  void add(String key) {
    addHash(hash(key));
  }

  void addHash(long value) {
    if (value == 0) {
      zero = true;
      return;
    }
    if ((size + 1) * 2 > table.length) {
      grow();
    }
    if (insert(table, value)) {
      size++;
    }
  }

  long size() {
    return size + (zero ? 1L : 0L);
  }

  private static boolean insert(long[] table, long value) {
    int mask = table.length - 1;
    int i = (int) (value ^ (value >>> 32)) & mask;
    while (table[i] != 0) {
      if (table[i] == value) {
        return false;
      }
      i = (i + 1) & mask;
    }
    table[i] = value;
    return true;
  }

  private void grow() {
    long[] bigger = new long[table.length * 2];
    for (long v : table) {
      if (v != 0) {
        insert(bigger, v);
      }
    }
    table = bigger;
  }

  /** FNV-1a, 64 bits, over the UTF-16 code units. */
  static long hash(String s) {
    long h = 0xcbf29ce484222325L;
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      h ^= c & 0xFF;
      h *= 0x100000001b3L;
      h ^= c >>> 8;
      h *= 0x100000001b3L;
    }
    return h;
  }
}
