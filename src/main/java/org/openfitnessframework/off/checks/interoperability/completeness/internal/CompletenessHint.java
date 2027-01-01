package org.openfitnessframework.off.checks.interoperability.completeness.internal;

import java.util.List;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.FindingKind;

/** What a provider should know about models and links that changes no number. */
enum CompletenessHint implements FindingKind {
  MODEL_DIFFERS(
      "This model file has other content than the one the parameters name; the one of the"
          + " parameters says what is mandatory."),
  REFERENCE_NOT_FOUND(
      "References of {name} name no object of this object type, so its values are not used. The"
          + " object is the first of {name} that has one.") {
    @Override
    public List<Quantity> quantities() {
      return List.of(new Quantity("references", "1"));
    }
  };

  private final String message;

  CompletenessHint(String message) {
    this.message = message;
  }

  @Override
  public String message() {
    return message;
  }
}
