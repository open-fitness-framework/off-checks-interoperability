package org.openfitnessframework.off.checks.interoperability.documentation.internal;

import java.util.List;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.FindingKind;

/** What a provider should know about an element that changes no number. */
enum ElementHint implements FindingKind {
  LOOKS_LIKE_CODES(
      "This text has only a few different values. If they are codes, list and explain them.",
      "differentValues"),
  PARTS_NOT_DESCRIBED(
      "The description names other parts of this property, but not this one.", "objects");

  private final String message;
  private final String quantity;

  ElementHint(String message, String quantity) {
    this.message = message;
    this.quantity = quantity;
  }

  @Override
  public String message() {
    return message;
  }

  @Override
  public List<Quantity> quantities() {
    return List.of(new Quantity(quantity, "1"));
  }
}
