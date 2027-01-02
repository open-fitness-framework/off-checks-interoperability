package org.openfitnessframework.off.checks.interoperability.evidence.internal;

import java.io.IOException;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * One of the datasets that a gap or a hint lies between. All sides are written in the same way, so
 * that none looks at fault.
 *
 * @param place its folder, and if there is one the object
 * @param linksInPart the number of links that are connected with the object, itself included, if
 *     that is what the gap is about
 * @param sharedCode what the object has in the terms of a pinned model, if that is what the hint is
 *     about; a code of that model, not of the data
 */
public record Side(Place place, OptionalLong linksInPart, Optional<ShownCode> sharedCode) {

  /**
   * A side without a number.
   *
   * @param place its folder, and if there is one the object
   * @return the side
   */
  public static Side of(Place place) {
    return new Side(place, OptionalLong.empty(), Optional.empty());
  }

  /**
   * A side whose object is connected with others.
   *
   * @param links the number of links in its connected part
   * @return the new side
   */
  public Side inPartOf(long links) {
    return new Side(place, OptionalLong.of(links), sharedCode);
  }

  /**
   * A side whose object has a code of a pinned model.
   *
   * @param code the code of the model
   * @return the new side
   */
  public Side withSharedCode(ShownCode code) {
    return new Side(place, linksInPart, Optional.of(code));
  }

  void write(JsonOut out) throws IOException {
    out.beginObject().name("place");
    place.write(out);
    if (linksInPart.isPresent()) {
      out.member("linksInPart", linksInPart.getAsLong());
    }
    if (sharedCode.isPresent()) {
      out.member("sharedCode", sharedCode.get().text());
    }
    out.endObject();
  }
}
