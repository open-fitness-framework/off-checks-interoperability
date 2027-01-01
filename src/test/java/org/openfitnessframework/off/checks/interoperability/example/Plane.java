package org.openfitnessframework.off.checks.interoperability.example;

/**
 * A flat map in metres around a meridian and a parallel: transverse Mercator on the ellipsoid GRS80
 * of ETRS89, with the series of Krüger. Only {@link StrictMath}, so that every computer gets the
 * same last digit.
 */
final class Plane {

  private static final double N = 1 / (2 * 298.257222101 - 1);
  private static final double E = 2 * StrictMath.sqrt(N) / (1 + N);
  private static final double RADIUS = 6_378_137 / (1 + N) * (1 + N * N / 4 + N * N * N * N / 64);
  private static final double[] FORWARD = {
    N / 2 - 2 * N * N / 3 + 5 * N * N * N / 16,
    13 * N * N / 48 - 3 * N * N * N / 5,
    61 * N * N * N / 240
  };
  private static final double[] BACKWARD = {
    N / 2 - 2 * N * N / 3 + 37 * N * N * N / 96, N * N / 48 + N * N * N / 15, 17 * N * N * N / 480
  };

  /** ETRS89 / UTM zone 32N (EPSG:25832): x is the easting, y the northing. */
  static final Plane UTM_32 = new Plane(9, 0, 0.9996, 500_000);

  private final double meridian;
  private final double scale;
  private final double east;
  private final double north;

  /**
   * A map that keeps lengths along its meridian.
   *
   * @param longitude the meridian in degrees, where x is 0
   * @param latitude the parallel in degrees, where y is 0 on the meridian
   */
  Plane(double longitude, double latitude) {
    this(longitude, latitude, 1, 0);
  }

  private Plane(double longitude, double latitude, double scale, double east) {
    this.meridian = longitude;
    this.scale = scale;
    this.east = east;
    this.north = scale * RADIUS * forward(longitude, latitude).y();
  }

  /**
   * A place on the map.
   *
   * @param longitude in degrees
   * @param latitude in degrees
   * @return the place in metres
   */
  Point point(double longitude, double latitude) {
    Point unit = forward(longitude, latitude);
    return new Point(east + scale * RADIUS * unit.x(), scale * RADIUS * unit.y() - north);
  }

  /**
   * The way back.
   *
   * @param place a place in metres
   * @return longitude as x and latitude as y, in degrees
   */
  Point degrees(Point place) {
    double eta = (place.x() - east) / (scale * RADIUS);
    double xi = (place.y() + north) / (scale * RADIUS);
    double eta1 = eta;
    double xi1 = xi;
    for (int j = 1; j <= BACKWARD.length; j++) {
      xi1 -= BACKWARD[j - 1] * StrictMath.sin(2 * j * xi) * StrictMath.cosh(2 * j * eta);
      eta1 -= BACKWARD[j - 1] * StrictMath.cos(2 * j * xi) * StrictMath.sinh(2 * j * eta);
    }
    double conformal = StrictMath.asin(StrictMath.sin(xi1) / StrictMath.cosh(eta1));
    double latitude = conformal;
    for (int i = 0; i < 8; i++) {
      double s = StrictMath.sin(latitude);
      latitude =
          StrictMath.asin(StrictMath.tanh(artanh(StrictMath.sin(conformal)) + E * artanh(E * s)));
    }
    double longitude = StrictMath.atan2(StrictMath.sinh(eta1), StrictMath.cos(xi1));
    return new Point(meridian + StrictMath.toDegrees(longitude), StrictMath.toDegrees(latitude));
  }

  private Point forward(double longitude, double latitude) {
    double sine = StrictMath.sin(StrictMath.toRadians(latitude));
    double lambda = StrictMath.toRadians(longitude - meridian);
    double t = StrictMath.sinh(artanh(sine) - E * artanh(E * sine));
    double xi1 = StrictMath.atan2(t, StrictMath.cos(lambda));
    double eta1 = artanh(StrictMath.sin(lambda) / StrictMath.sqrt(1 + t * t));
    double xi = xi1;
    double eta = eta1;
    for (int j = 1; j <= FORWARD.length; j++) {
      xi += FORWARD[j - 1] * StrictMath.sin(2 * j * xi1) * StrictMath.cosh(2 * j * eta1);
      eta += FORWARD[j - 1] * StrictMath.cos(2 * j * xi1) * StrictMath.sinh(2 * j * eta1);
    }
    return new Point(eta, xi);
  }

  private static double artanh(double x) {
    return StrictMath.log((1 + x) / (1 - x)) / 2;
  }
}
