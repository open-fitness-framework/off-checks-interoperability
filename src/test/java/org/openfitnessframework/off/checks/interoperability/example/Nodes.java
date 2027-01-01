package org.openfitnessframework.off.checks.interoperability.example;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The nodes of a network: the ends of its links, and nothing else. Where two roads only cross, as
 * at a bridge, there is none (PROJ-9 EC-3).
 */
final class Nodes {

  private final List<Point> places;
  private final Map<Point, Integer> numbers = new LinkedHashMap<>();
  private final Map<Point, Integer> degrees = new LinkedHashMap<>();

  private Nodes(List<Link> links) {
    for (Link link : links) {
      for (Point end : List.of(link.start(), link.end())) {
        numbers.putIfAbsent(end, numbers.size() + 1);
        degrees.merge(end, 1, Integer::sum);
      }
    }
    places = new ArrayList<>(numbers.keySet());
  }

  static Nodes of(List<Link> links) {
    return new Nodes(links);
  }

  /** The places, in the order of their numbers. */
  List<Point> places() {
    return places;
  }

  /** The number of a node, from 1. */
  int number(Point place) {
    return Objects.requireNonNull(numbers.get(place));
  }

  /** How many links meet at a node. */
  int degree(Point place) {
    return Objects.requireNonNull(degrees.get(place));
  }
}
