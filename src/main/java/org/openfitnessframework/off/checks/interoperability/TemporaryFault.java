package org.openfitnessframework.off.checks.interoperability;

import java.io.IOException;

final class TemporaryFault {
  private TemporaryFault() {}

  static Process start() throws IOException {
    return new ProcessBuilder("true").start();
  }
}
