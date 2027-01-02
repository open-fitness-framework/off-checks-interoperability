package org.openfitnessframework.off.checks.interoperability.evidence.internal;

import java.io.IOException;
import java.util.OptionalLong;

/**
 * One of the datasets that a gap lies between. All sides of a gap are written in the same way, so
 * that none looks at fault.
 *
 * @param place its folder, and if there is one the object
 * @param linksInPart the number of links that are connected with the object, itself included, if
 *     that is what the gap is about
 */
public record Side(Place place, OptionalLong linksInPart) {

  /**
   * A side without a number.
   *
   * @param place its folder, and if there is one the object
   * @return the side
   */
  public static Side of(Place place) {
    return new Side(place, OptionalLong.empty());
  }

  void write(JsonOut out) throws IOException {
    out.beginObject().name("place");
    place.write(out);
    if (linksInPart.isPresent()) {
      out.member("linksInPart", linksInPart.getAsLong());
    }
    out.endObject();
  }
}
