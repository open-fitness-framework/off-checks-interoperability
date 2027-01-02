package org.openfitnessframework.off.checks.interoperability.dataset.internal;

/**
 * A position in ETRS89 on the ellipsoid GRS 1980.
 *
 * @param latitude the latitude in degrees
 * @param longitude the longitude in degrees, positive to the east
 */
public record Position(double latitude, double longitude) {

  /** The semi-major axis in metres. */
  static final double AXIS = 6_378_137;

  /** The flattening. */
  static final double FLATTENING = 1 / 298.257222101;

  private static final double ECCENTRICITY_SQUARED = FLATTENING * (2 - FLATTENING);

  /**
   * The distance to another position: the straight line between both points of the ellipsoid. Up to
   * 1 km it is shorter than the way on the ellipsoid by about a millionth of a metre. It is the
   * same in both directions and on every computer.
   *
   * @param other the other position
   * @return the distance in metres
   */
  public double distance(Position other) {
    double[] here = point();
    double[] there = other.point();
    double sum = 0;
    for (int i = 0; i < here.length; i++) {
      double d = here[i] - there[i];
      sum += d * d;
    }
    return StrictMath.sqrt(sum);
  }

  /** The place in space in metres from the centre of the ellipsoid. */
  private double[] point() {
    double phi = StrictMath.toRadians(latitude);
    double lambda = StrictMath.toRadians(longitude);
    double sine = StrictMath.sin(phi);
    double radius = AXIS / StrictMath.sqrt(1 - ECCENTRICITY_SQUARED * sine * sine);
    double across = radius * StrictMath.cos(phi);
    return new double[] {
      across * StrictMath.cos(lambda),
      across * StrictMath.sin(lambda),
      radius * (1 - ECCENTRICITY_SQUARED) * sine
    };
  }
}
