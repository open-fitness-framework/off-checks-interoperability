package org.openfitnessframework.off.checks.interoperability.completeness.internal;

import java.util.List;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.FindingKind;

/** Why mandatory values are missing. */
enum CompletenessGap implements FindingKind {
  OBJECT_TYPE_MISSING(
      true,
      "The data has no objects described with the model {name}; it counts as if it had as many"
          + " objects as the largest object type of the other models."),
  ELEMENT_NOT_LOCATED(
      true, "The description does not say where the mandatory property {name} is in the data."),
  ELEMENT_NEVER_FILLED(true, "No object has a value for the mandatory property {name}."),
  VALUE_MISSING(false, "The mandatory property {name} has no value."),
  VALUE_MISSING_WITH_REASON(
      false, "The mandatory property {name} has no value; the data says why."),
  VALUE_AMBIGUOUS(
      false,
      "The mandatory property {name} has several different values through links; none was used.");

  private final boolean counted;
  private final String message;

  CompletenessGap(boolean counted, String message) {
    this.counted = counted;
    this.message = message;
  }

  @Override
  public String message() {
    return message;
  }

  @Override
  public List<Quantity> quantities() {
    return counted ? List.of(new Quantity("objects", "1")) : List.of();
  }
}
