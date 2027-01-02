package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * A reference system whose positions can be converted to ETRS89: ETRS89 in degrees, or ETRS89 / UTM
 * zone 31, 32 or 33. The conversion is the inverse transverse Mercator projection with the series
 * of Krüger, which up to 9 degrees from the central meridian differs from PROJ by less than 0.1 mm.
 * Only {@link StrictMath}, so that every computer gets the same last digit.
 */
final class CommonSystem {

  // the area of ETRS89 in the EPSG register, as in PROJ 9.5.1
  private static final double SOUTH = 33.26;
  private static final double NORTH = 84.73;
  private static final double WEST = -16.1;
  private static final double EAST = 38.01;

  /** How far a position may be from the central meridian of its zone, in degrees. */
  private static final double WIDTH = 9;

  /** The precision of the conversion, in degrees: about 1 mm. */
  private static final double ROUNDING = 1e-8;

  private static final double N = Position.FLATTENING / (2 - Position.FLATTENING);
  private static final double E = 2 * StrictMath.sqrt(N) / (1 + N);
  private static final double SCALED_RADIUS =
      0.9996 * Position.AXIS / (1 + N) * (1 + N * N / 4 + N * N * N * N / 64);
  private static final double FALSE_EASTING = 500_000;
  private static final double[] SERIES = {
    N / 2 - 2 * N * N / 3 + 37 * N * N * N / 96, N * N / 48 + N * N * N / 15, 17 * N * N * N / 480
  };

  /** More than the largest distance from the meridian in the area; farther the series fails. */
  private static final double MAX_ETA = 0.2;

  private static final int ITERATIONS = 8;

  private static final Map<Integer, CommonSystem> BY_CODE =
      Map.of(
          4258, new CommonSystem(false, 0, true),
          25831, new CommonSystem(true, 3, false),
          25832, new CommonSystem(true, 9, false),
          25833, new CommonSystem(true, 15, false),
          3043, new CommonSystem(true, 3, true),
          3044, new CommonSystem(true, 9, true),
          3045, new CommonSystem(true, 15, true));

  private final boolean projected;
  private final double meridian;
  private final boolean northFirst;

  private CommonSystem(boolean projected, double meridian, boolean northFirst) {
    this.projected = projected;
    this.meridian = meridian;
    this.northFirst = northFirst;
  }

  /** The system with a code, or {@code null} if it is not supported. */
  static @Nullable CommonSystem of(int epsg) {
    return BY_CODE.get(epsg);
  }

  /** Whether the register puts the axis to the north before the one to the east. */
  boolean isNorthFirst() {
    return northFirst;
  }

  /**
   * The position in ETRS89.
   *
   * @param east the number on the axis to the east, in the unit of the system
   * @param north the number on the axis to the north
   * @return the position, or {@code null} outside the area
   */
  @Nullable Position position(double east, double north) {
    if (!projected) {
      return isInArea(north, east, 0) ? new Position(north, east) : null;
    }
    double xi = north / SCALED_RADIUS;
    double eta = (east - FALSE_EASTING) / SCALED_RADIUS;
    // between equator and pole; one trip around the earth farther the numbers would look right
    if (!(xi > 0 && xi < StrictMath.PI / 2 && StrictMath.abs(eta) < MAX_ETA)) {
      return null;
    }
    Position position = fromZone(xi, eta);
    return StrictMath.abs(position.longitude() - meridian) <= WIDTH + ROUNDING
            && isInArea(position.latitude(), position.longitude(), ROUNDING)
        ? position
        : null;
  }

  private static boolean isInArea(double latitude, double longitude, double rounding) {
    return latitude >= SOUTH - rounding
        && latitude <= NORTH + rounding
        && longitude >= WEST - rounding
        && longitude <= EAST + rounding;
  }

  private Position fromZone(double xi, double eta) {
    double eta1 = eta;
    double xi1 = xi;
    for (int j = 1; j <= SERIES.length; j++) {
      xi1 -= SERIES[j - 1] * StrictMath.sin(2 * j * xi) * StrictMath.cosh(2 * j * eta);
      eta1 -= SERIES[j - 1] * StrictMath.cos(2 * j * xi) * StrictMath.sinh(2 * j * eta);
    }
    double conformal = StrictMath.sin(xi1) / StrictMath.cosh(eta1);
    double isometric = artanh(conformal);
    double sine = conformal;
    for (int i = 0; i < ITERATIONS; i++) {
      sine = StrictMath.tanh(isometric + E * artanh(E * sine));
    }
    double longitude = StrictMath.atan2(StrictMath.sinh(eta1), StrictMath.cos(xi1));
    return new Position(
        StrictMath.toDegrees(StrictMath.asin(sine)), meridian + StrictMath.toDegrees(longitude));
  }

  private static double artanh(double x) {
    return StrictMath.log((1 + x) / (1 - x)) / 2;
  }
}
