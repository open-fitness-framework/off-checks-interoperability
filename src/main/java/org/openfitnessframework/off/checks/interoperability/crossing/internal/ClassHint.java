package org.openfitnessframework.off.checks.interoperability.crossing.internal;

import org.openfitnessframework.off.checks.interoperability.evidence.internal.FindingKind;

/** What people should know about classes that can be compared; it changes no number. */
enum ClassHint implements FindingKind {
  CLASS_DIFFERS(
      "Both links have a class with a shared meaning, but not the same one. A class is a rank"
          + " within each network, so a difference is no mistake.");

  private final String message;

  ClassHint(String message) {
    this.message = message;
  }

  @Override
  public String message() {
    return message;
  }
}
