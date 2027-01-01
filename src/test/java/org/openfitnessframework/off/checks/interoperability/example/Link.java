package org.openfitnessframework.off.checks.interoperability.example;

import java.util.ArrayList;
import java.util.List;

/**
 * A stretch of road.
 *
 * @param rank how important it is, from 1 to 4
 * @param crossing the number of the crossing where its last point is, or 0
 * @param line its shape
 */
record Link(int rank, int crossing, List<Point> line) {

  Link {
    line = List.copyOf(line);
  }

  Point start() {
    return line.getFirst();
  }

  Point end() {
    return line.getLast();
  }

  /** The end that is not this one. */
  Point other(Point end) {
    return end.equals(start()) ? end() : start();
  }

  double length() {
    double length = 0;
    for (int i = 1; i < line.size(); i++) {
      length += line.get(i - 1).distance(line.get(i));
    }
    return length;
  }

  Link withRank(int other) {
    return new Link(other, crossing, line);
  }

  /**
   * Bends the last stretch so that the link ends at a place (PROJ-9 EC-2).
   *
   * @param target the new end
   * @param stretch how long the bend is at most, in metres
   * @return the link; before the bend nothing has changed
   */
  Link endingAt(Point target, double stretch) {
    double length = length();
    double bend = Math.min(stretch, length);
    double dx = target.x() - end().x();
    double dy = target.y() - end().y();
    List<Point> bent = new ArrayList<>();
    double left = length;
    Point last = start();
    for (Point point : line) {
      double step = last.distance(point);
      if (left > bend && left - step < bend) {
        bent.add(last.towards(point, (left - bend) / step));
      }
      left -= step;
      double share = Math.max(0, 1 - Math.max(0, left) / bend);
      bent.add(new Point(point.x() + share * dx, point.y() + share * dy));
      last = point;
    }
    bent.set(bent.size() - 1, target);
    return new Link(rank, crossing, bent);
  }

  /**
   * The link without its last metres.
   *
   * @param metres less than its last segment is long
   * @return the link; only its last point has changed
   */
  Link shortened(double metres) {
    Point before = line.get(line.size() - 2);
    double segment = before.distance(end());
    if (segment <= metres) {
      throw new IllegalStateException("the last segment is only " + segment + " m long");
    }
    List<Point> shorter = new ArrayList<>(line);
    shorter.set(line.size() - 1, end().towards(before, metres / segment));
    return new Link(rank, crossing, shorter);
  }
}
