package org.openfitnessframework.off.checks.interoperability.example;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The road networks of Auria and Borea, in metres on the map {@link Extract#SEA}: selected from the
 * extracts, bent to the crossings, with the same class on both sides of each.
 *
 * @param auria the links of Auria, each ending at its crossing
 * @param borea the links of Borea
 */
record Countries(List<Link> auria, List<Link> borea) {

  /** The crossing where the road of Auria ends too early in version 1. */
  static final int GAP = 4;

  /** The crossing of the road with the class that Borea does not explain in version 1. */
  static final int UNEXPLAINED = 7;

  /** How many links a country has at most. */
  static final int MOST_LINKS = 380;

  private static final double BEND = 400;
  private static final double GAP_METRES = 15;

  /**
   * Makes both networks.
   *
   * @param sources the folder with the extracts
   * @return the networks
   */
  static Countries from(Path sources) {
    List<Link> auria = network(sources.resolve("auria.geojson"));
    List<Link> borea = network(sources.resolve("borea.geojson"));
    // a road takes the class of its continuation, if that is the more important one; this can
    // reach another crossing at its other end
    for (boolean changed = true; changed; ) {
      changed = false;
      for (int crossing = 1; crossing <= Border.CROSSINGS.size(); crossing++) {
        int here = at(auria, crossing).rank();
        int there = at(borea, crossing).rank();
        if (here != there) {
          auria = raised(auria, crossing, Math.min(here, there));
          borea = raised(borea, crossing, Math.min(here, there));
          changed = true;
        }
      }
    }
    return new Countries(auria, borea);
  }

  /** The links of version 1 of Auria: one road ends 15 m before its crossing. */
  List<Link> auriaWithGap() {
    return auria.stream().map(l -> l.crossing() == GAP ? l.shortened(GAP_METRES) : l).toList();
  }

  /** The link that ends at a crossing. */
  static Link at(List<Link> links, int crossing) {
    return links.stream().filter(l -> l.crossing() == crossing).findFirst().orElseThrow();
  }

  private static List<Link> network(Path file) {
    List<Link> links = new ArrayList<>();
    for (Link link : Selection.of(Extract.moved(file), MOST_LINKS)) {
      if (link.crossing() == 0) {
        links.add(link);
      } else {
        Point agreed = Border.crossing(link.crossing());
        links.add(link.endingAt(Extract.SEA.point(agreed.x(), agreed.y()), BEND));
      }
    }
    return links;
  }

  private static List<Link> raised(List<Link> links, int crossing, int rank) {
    Road road = Road.of(links).stream().filter(r -> r.reaches(crossing)).findFirst().orElseThrow();
    return links.stream().map(l -> road.links().contains(l) ? l.withRank(rank) : l).toList();
  }
}
