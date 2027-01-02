package org.openfitnessframework.off.checks.interoperability.crossing.internal;

import java.util.List;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.FindingKind;

/** Why links cannot be compared at all. */
enum SystemProblem implements FindingKind {
  NOT_SUPPORTED("Links use EPSG {number}, which cannot be brought into the common system."),
  UNKNOWN("Links name no reference system, or one that is not recognised.");

  private final String message;

  SystemProblem(String message) {
    this.message = message;
  }

  @Override
  public String code() {
    return Comparison.REFERENCE_SYSTEM_NOT_SUPPORTED;
  }

  @Override
  public String message() {
    return message;
  }

  @Override
  public List<Quantity> quantities() {
    return List.of(new Quantity("links", "1"));
  }
}
