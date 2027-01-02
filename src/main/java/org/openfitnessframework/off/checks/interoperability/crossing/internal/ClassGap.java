package org.openfitnessframework.off.checks.interoperability.crossing.internal;

import org.openfitnessframework.off.checks.interoperability.evidence.internal.FindingKind;

/** Why a side is the cause that the classes at a crossing cannot be compared. */
enum ClassGap implements FindingKind {
  ROAD_MISSING(
      "The network named as side has no link that ends at this crossing, at most {number} m away"
          + " from it. An end near several crossings belongs to the nearest."),
  CLASS_MISSING(
      "The link named as side has no class that could be compared: no value, or several different"
          + " ones."),
  CLASS_NOT_EXPLAINED(
      "The class of the link named as side has no shared meaning: the pinned model does not list"
          + " this code, and the description maps it to none that the model lists.");

  private final String message;

  ClassGap(String message) {
    this.message = message;
  }

  @Override
  public String message() {
    return message;
  }
}
