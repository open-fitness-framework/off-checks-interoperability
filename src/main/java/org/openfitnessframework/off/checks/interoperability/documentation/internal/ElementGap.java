package org.openfitnessframework.off.checks.interoperability.documentation.internal;

import org.openfitnessframework.off.checks.interoperability.evidence.internal.FindingKind;

/** Why an element is not explained. Key elements have sentences, and so groups, of their own. */
enum ElementGap implements FindingKind {
  NOT_DESCRIBED("The description does not mention this key element."),
  NO_EXPLANATION("This key element has no title or description with a word in it."),
  REPEATS_NAME("The title and the description of this key element only repeat its name."),
  UNIT_MISSING("This key element is a number without a unit; the unit 1 says that it has none."),
  NO_EXPLANATION_OTHER(
      "This element has no title or description with a word in it. It is not a key element."),
  REPEATS_NAME_OTHER(
      "The title and the description of this element only repeat its name. It is not a key"
          + " element."),
  UNIT_MISSING_OTHER(
      "This element is a number without a unit; the unit 1 says that it has none. It is not a key"
          + " element.");

  private final String message;

  ElementGap(String message) {
    this.message = message;
  }

  /** The same reason for an element that is not key. What is not described is always key. */
  ElementGap of(boolean isKey) {
    return isKey ? this : valueOf(name() + "_OTHER");
  }

  @Override
  public String code() {
    return name().replace("_OTHER", "");
  }

  @Override
  public String message() {
    return message;
  }
}
