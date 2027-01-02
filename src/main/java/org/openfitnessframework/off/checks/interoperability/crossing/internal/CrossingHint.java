package org.openfitnessframework.off.checks.interoperability.crossing.internal;

import java.util.List;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.FindingKind;

/** What people should know about a network that changes no number. */
enum CrossingHint implements FindingKind {
  SEPARATE_PARTS(
      "parts",
      "Parts of this network are not connected with its main network, the largest connected"
          + " part."),
  LINE_WITHOUT_ENDS(
      "links",
      "Links of this network have no ends that can be used, so they are found at no crossing. The"
          + " object is the first one."),
  NETWORKS_FOUND(
      "datasets",
      "So many datasets have an object type with this model. The check compares exactly two.");

  private final String counted;
  private final String message;

  CrossingHint(String counted, String message) {
    this.counted = counted;
    this.message = message;
  }

  @Override
  public String message() {
    return message;
  }

  @Override
  public List<Quantity> quantities() {
    return List.of(new Quantity(counted, "1"));
  }
}
