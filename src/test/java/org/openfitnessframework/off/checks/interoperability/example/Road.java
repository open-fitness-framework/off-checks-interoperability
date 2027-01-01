package org.openfitnessframework.off.checks.interoperability.example;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Links of one class that follow each other, as under one road number.
 *
 * @param rank the class of all its links
 * @param links the links from one end to the other
 */
record Road(int rank, List<Link> links) {

  /** A road does not turn more than this at a junction, in radians. */
  private static final double SHARPEST_TURN = 1.1;

  Road {
    links = List.copyOf(links);
  }

  /** Whether the road has the link of a crossing. */
  boolean reaches(int crossing) {
    return links.stream().anyMatch(l -> l.crossing() == crossing);
  }

  /**
   * Divides a network into roads: every link belongs to exactly one.
   *
   * @param network the links
   * @return the roads, the most important classes first, then from long to short
   */
  static List<Road> of(List<Link> network) {
    Map<Point, List<Link>> ends = Selection.ends(network);
    Set<Link> used = new HashSet<>();
    List<Link> byImportance =
        network.stream()
            .sorted(
                Comparator.comparingInt(Link::rank)
                    .thenComparing(Comparator.comparingDouble(Link::length).reversed()))
            .toList();
    List<Road> roads = new ArrayList<>();
    for (Link first : byImportance) {
      if (used.add(first)) {
        Deque<Link> chain = new ArrayDeque<>(List.of(first));
        Set<Point> visited = new HashSet<>(List.of(first.start(), first.end()));
        extend(first, first.end(), ends, used, visited).forEach(chain::addLast);
        extend(first, first.start(), ends, used, visited).forEach(chain::addFirst);
        roads.add(new Road(first.rank(), List.copyOf(chain)));
      }
    }
    roads.sort(
        Comparator.comparingInt(Road::rank)
            .thenComparing(
                Comparator.comparingDouble(
                        (Road r) -> r.links().stream().mapToDouble(Link::length).sum())
                    .reversed()));
    return List.copyOf(roads);
  }

  private static List<Link> extend(
      Link from, Point at, Map<Point, List<Link>> ends, Set<Link> used, Set<Point> visited) {
    List<Link> more = new ArrayList<>();
    Link last = from;
    Point end = at;
    while (true) {
      Link best = null;
      double least = SHARPEST_TURN;
      for (Link link : ends.getOrDefault(end, List.of())) {
        double turn = turn(last, link, end);
        if (link.rank() == from.rank()
            && !used.contains(link)
            && !visited.contains(link.other(end))
            && turn < least) {
          best = link;
          least = turn;
        }
      }
      if (best == null) {
        return more;
      }
      used.add(best);
      more.add(best);
      end = best.other(end);
      visited.add(end);
      last = best;
    }
  }

  /** How much the way turns from one link to another at their common end. */
  private static double turn(Link from, Link to, Point end) {
    double turn = Math.abs(direction(from, end) - direction(to, end));
    return Math.abs(StrictMath.PI - turn);
  }

  /** The direction in which a link leaves one of its ends. */
  private static double direction(Link link, Point end) {
    List<Point> line = link.line();
    Point next = end.equals(link.start()) ? line.get(1) : line.get(line.size() - 2);
    return StrictMath.atan2(next.y() - end.y(), next.x() - end.x());
  }
}
