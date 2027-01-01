package org.openfitnessframework.off.checks.interoperability.documentation.internal;

import java.util.List;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.FindingKind;

/** Why a code in use is not explained. */
enum CodeGap implements FindingKind {
  NO_TARGET("The description does not say which listed code this code stands for."),
  TARGET_NOT_EXPLAINED(
      "The listed code that this code stands for has no explanation that says more than the code.");

  private final String message;

  CodeGap(String message) {
    this.message = message;
  }

  @Override
  public String code() {
    return "CODE_NOT_EXPLAINED";
  }

  @Override
  public String message() {
    return message;
  }

  @Override
  public List<Quantity> quantities() {
    return List.of(new Quantity("objects", "1"));
  }
}
