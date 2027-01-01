package org.openfitnessframework.off.checks.interoperability.example;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Chooses the links of a country (PROJ-9 EC-1). */
final class Selection {

  private Selection() {}

  /**
   * The connected part with the crossings. If it is too large, links are left out, the lowest
   * classes first, as long as the rest stays connected.
   *
   * @param links all links
   * @param most how many may stay
   * @return the links that stay, in their order
   */
  static List<Link> of(List<Link> links, int most) {
    Link first = links.stream().filter(l -> l.crossing() > 0).findFirst().orElseThrow();
    List<Link> kept = new ArrayList<>(connected(links, first));
    if (!kept.containsAll(links.stream().filter(l -> l.crossing() > 0).toList())) {
      throw new IllegalStateException("the crossings are not connected with each other");
    }
    for (int rank = 4; rank > 0 && kept.size() > most; rank--) {
      for (Link link : List.copyOf(kept)) {
        if (link.rank() != rank || link.crossing() > 0 || kept.size() <= most) {
          continue;
        }
        List<Link> rest = new ArrayList<>(kept);
        rest.remove(link);
        if (connected(rest, first).size() == rest.size()) {
          kept = rest;
        }
      }
    }
    return List.copyOf(kept);
  }

  /** The links that can be reached from one of them, in their order. */
  static List<Link> connected(List<Link> links, Link first) {
    Map<Point, List<Link>> ends = ends(links);
    Set<Link> reached = new HashSet<>();
    Deque<Link> next = new ArrayDeque<>(List.of(first));
    reached.add(first);
    while (!next.isEmpty()) {
      Link link = next.remove();
      for (Point end : List.of(link.start(), link.end())) {
        for (Link neighbour : ends.getOrDefault(end, List.of())) {
          if (reached.add(neighbour)) {
            next.add(neighbour);
          }
        }
      }
    }
    return links.stream().filter(reached::contains).toList();
  }

  /** The links at each end, in their order. */
  static Map<Point, List<Link>> ends(List<Link> links) {
    Map<Point, List<Link>> ends = new HashMap<>();
    for (Link link : links) {
      ends.computeIfAbsent(link.start(), p -> new ArrayList<>()).add(link);
      if (!link.start().equals(link.end())) {
        ends.computeIfAbsent(link.end(), p -> new ArrayList<>()).add(link);
      }
    }
    return ends;
  }
}
