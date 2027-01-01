package org.openfitnessframework.off.checks.interoperability;

import java.net.URI;

final class TemporaryFault {
  private TemporaryFault() {}

  static String host() {
    return URI.create("https://example.org/").getHost();
  }
}
