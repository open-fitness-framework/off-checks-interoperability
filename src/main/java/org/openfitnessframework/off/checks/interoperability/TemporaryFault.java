package org.openfitnessframework.off.checks.interoperability;

final class TemporaryFault {
  private TemporaryFault() {}

  static void forgottenThrow() {
    new IllegalStateException("never thrown");
  }
}
