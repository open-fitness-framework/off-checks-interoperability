package org.openfitnessframework.off.checks.interoperability.example;

/**
 * A place: metres on a map, or longitude and latitude in degrees.
 *
 * @param x to the east
 * @param y to the north
 */
record Point(double x, double y) {

  /** The distance to another place, in the unit of both. */
  double distance(Point other) {
    return StrictMath.hypot(x - other.x, y - other.y);
  }

  /**
   * The place at a share of the way to another one.
   *
   * @param other the other place
   * @param share 0 is here, 1 is there
   */
  Point towards(Point other, double share) {
    return new Point(x + share * (other.x - x), y + share * (other.y - y));
  }
}
