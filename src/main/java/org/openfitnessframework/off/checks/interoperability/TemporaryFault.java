package org.openfitnessframework.off.checks.interoperability;

final class TemporaryFault {
  private TemporaryFault() {}

  static boolean bothPositive(int a, int b) {
    return a > 0 && b > 0;
  }
}
