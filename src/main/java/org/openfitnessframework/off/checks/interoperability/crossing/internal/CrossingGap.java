package org.openfitnessframework.off.checks.interoperability.crossing.internal;

import java.util.List;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.FindingKind;

/** Why two networks are not connected at a crossing. The first one that applies is reported. */
enum CrossingGap implements FindingKind {
  ROAD_MISSING(
      "The networks named as sides have no link that ends at this crossing, at most {number} m"
          + " away from it. An end near several crossings belongs to the nearest."),
  NOT_ON_MAIN_NETWORK(
      "The networks named as sides have links that end at this crossing, but none of them is"
          + " connected with the main network, the largest connected part. Named is the nearest"
          + " link, with the number of links of its part."),
  TOO_FAR_APART(
      "The nearest two ends of both main networks at this crossing are more than {number} m"
          + " apart.") {
    @Override
    public List<Quantity> quantities() {
      return List.of(new Quantity("distance", "m"));
    }
  };

  private final String message;

  CrossingGap(String message) {
    this.message = message;
  }

  @Override
  public String message() {
    return message;
  }
}
