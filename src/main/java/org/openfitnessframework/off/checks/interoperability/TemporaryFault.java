package org.openfitnessframework.off.checks.interoperability;

final class TemporaryFault {
  private TemporaryFault() {}

  static int untested(int value) {
    int doubled = value * 2;
    return doubled + 1;
  }
}
