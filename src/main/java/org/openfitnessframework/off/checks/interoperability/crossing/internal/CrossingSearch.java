package org.openfitnessframework.off.checks.interoperability.crossing.internal;

import java.util.List;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.Position;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.ListedPoint;

/**
 * Finds the crossing that an end belongs to: the nearest one that is not farther away than the
 * search radius, and of several at the same distance the first of the list. The positions of the
 * list are WGS 84, those of the data ETRS89; they are taken as the same, because a crossing only
 * says where to look.
 */
public final class CrossingSearch {

  /** Less than the metres of a degree of latitude anywhere on the ellipsoid. */
  static final double METRES_PER_DEGREE = 110_000;

  private final List<ListedPoint> points;
  private final Position[] positions;

  /** Less than the metres of a degree of longitude near each crossing. */
  private final double[] metresEast;

  private final long radius;

  /**
   * A search.
   *
   * @param points the crossings in the order of the list
   * @param radiusMetres the search radius
   */
  public CrossingSearch(List<ListedPoint> points, int radiusMetres) {
    this.points = List.copyOf(points);
    this.radius = radiusMetres * 1_000L;
    this.positions = new Position[points.size()];
    this.metresEast = new double[points.size()];
    for (int i = 0; i < positions.length; i++) {
      ListedPoint point = points.get(i);
      positions[i] = new Position(point.latitude(), point.longitude());
      double cosine = StrictMath.cos(StrictMath.toRadians(point.latitude()));
      metresEast[i] = METRES_PER_DEGREE * 0.99 * cosine;
    }
  }

  /**
   * The number of crossings.
   *
   * @return the number
   */
  public int size() {
    return points.size();
  }

  /** The search radius in metres. */
  long radiusMetres() {
    return radius / 1_000;
  }

  /** The crossings in the order of the list. */
  List<ListedPoint> points() {
    return points;
  }

  /**
   * The distance of two positions in whole millimetres, the precision of positions in ETRS89. All
   * comparisons use it, so that the last digit of a calculation decides nothing.
   */
  static long millimetres(double metres) {
    return StrictMath.round(metres * 1_000);
  }

  /** The number of the crossing that an end belongs to, or -1. */
  int find(Position end) {
    int found = -1;
    double nearest = 0;
    // one metre more than the radius, so that the rough comparison never excludes too much
    double reach = radius / 1_000.0 + 1;
    for (int i = 0; i < positions.length; i++) {
      Position crossing = positions[i];
      if (StrictMath.abs(end.latitude() - crossing.latitude()) * METRES_PER_DEGREE > reach
          || StrictMath.abs(end.longitude() - crossing.longitude()) * metresEast[i] > reach) {
        continue;
      }
      double distance = crossing.distance(end);
      if (millimetres(distance) <= radius && (found < 0 || distance < nearest)) {
        found = i;
        nearest = distance;
      }
    }
    return found;
  }

  /** How far an end is from a crossing, in metres. */
  double distance(int crossing, Position end) {
    return positions[crossing].distance(end);
  }
}
