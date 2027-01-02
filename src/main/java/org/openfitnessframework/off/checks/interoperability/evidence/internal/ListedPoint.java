package org.openfitnessframework.off.checks.interoperability.evidence.internal;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Pattern;

/**
 * A point of a public list that the parameters of a check name as a pinned file, such as an agreed
 * crossing. It is no value from the data, so evidence may hold its id and its position. Never make
 * one from a position of the data.
 *
 * @param id its id in the list, 1 to 50 characters of {@code [A-Za-z0-9._-]}
 * @param longitude its longitude in degrees
 * @param latitude its latitude in degrees
 */
public record ListedPoint(String id, double longitude, double latitude) {

  private static final Pattern ID = Pattern.compile("[A-Za-z0-9._-]{1,50}");

  /** The decimal places of a position in the evidence, a tenth of a millimetre. */
  private static final int SCALE = 9;

  /** Refuses everything that the format of a list refuses. */
  public ListedPoint {
    if (!isId(id) || !isPosition(longitude, latitude)) {
      throw new IllegalArgumentException("a listed point has a short id and a position in degrees");
    }
  }

  /**
   * Whether a text can be the id of a point.
   *
   * @param text the text
   * @return whether it has 1 to 50 of the characters that are allowed
   */
  public static boolean isId(String text) {
    return ID.matcher(text).matches();
  }

  /**
   * Whether two numbers can be a position.
   *
   * @param longitude the longitude in degrees
   * @param latitude the latitude in degrees
   * @return whether both are in their range
   */
  public static boolean isPosition(double longitude, double latitude) {
    return longitude >= -180 && longitude <= 180 && latitude >= -90 && latitude <= 90;
  }

  void write(JsonOut out) throws IOException {
    out.beginObject().member("id", id);
    out.name("longitude").value(shown(longitude));
    out.name("latitude").value(shown(latitude)).endObject();
  }

  private static BigDecimal shown(double degrees) {
    return BigDecimal.valueOf(degrees).setScale(SCALE, RoundingMode.HALF_UP).stripTrailingZeros();
  }
}
