package org.openfitnessframework.off.checks.interoperability.crossing.internal;

import java.util.List;
import java.util.Optional;
import org.openfitnessframework.off.checks.interoperability.crossing.internal.Network.End;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceWriter;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Finding;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.ListedPoint;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Part;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Place;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Side;

/**
 * Looks at every crossing of a list whether the classes of the links of both networks have a shared
 * meaning. Both networks are treated alike: in the other order, only the order in which they are
 * named changes.
 */
public final class ClassComparison {

  /**
   * How many crossings there are.
   *
   * @param comparable those at which both classes have a shared meaning
   * @param equal those of them at which it is the same
   */
  public record Numbers(long comparable, long equal) {}

  private ClassComparison() {}

  /**
   * Compares the classes of two networks.
   *
   * @param networks both, in the order of their folders
   * @param search the crossings
   * @param evidence receives every comparable crossing as met, a gap for each side that is a cause,
   *     and the hints
   * @return the number of crossings; the evidence counts gaps, and a crossing may have two
   * @throws InterruptedException if the check was interrupted
   */
  public static Numbers run(List<Network> networks, CrossingSearch search, EvidenceWriter evidence)
      throws InterruptedException {
    long comparable = 0;
    long equal = 0;
    for (int i = 0; i < search.points().size(); i++) {
      ListedPoint point = search.points().get(i);
      List<Optional<End>> ends = ends(networks, i);
      boolean isComparable = true;
      for (int side = 0; side < ends.size(); side++) {
        isComparable &= isShared(networks.get(side), ends.get(side), point, search, evidence);
      }
      if (!isComparable) {
        continue;
      }
      comparable++;
      evidence.met();
      if (ends.stream().map(end -> shared(end).code()).distinct().count() == 1) {
        equal++;
      } else {
        evidence.hint(differs(networks, ends, point));
      }
    }
    networks.forEach(network -> Comparison.hints(network, evidence));
    return new Numbers(comparable, equal);
  }

  /**
   * The end of each network whose link is compared: the nearest pair on both main networks; without
   * such a pair, of each network the end nearest to the crossing, on its main network if there is
   * one.
   */
  private static List<Optional<End>> ends(List<Network> networks, int crossing)
      throws InterruptedException {
    Optional<Comparison.Pair> pair =
        Comparison.nearestOnMainNetworks(networks.get(0), networks.get(1), crossing);
    return pair.isPresent()
        ? List.of(Optional.of(pair.get().one()), Optional.of(pair.get().two()))
        : networks.stream().map(network -> nearest(network, crossing)).toList();
  }

  private static Optional<End> nearest(Network network, int crossing) {
    List<End> ends = network.ends(crossing);
    return Comparison.nearestToCrossing(ends.stream().filter(network::isOnMainNetwork).toList())
        .or(() -> Comparison.nearestToCrossing(ends));
  }

  /** Whether the class of one side has a shared meaning; if not, that is a gap. */
  private static boolean isShared(
      Network network,
      Optional<End> end,
      ListedPoint point,
      CrossingSearch search,
      EvidenceWriter evidence) {
    Place place = Place.crossing(point);
    if (end.isEmpty()) {
      evidence.gap(
          Finding.of(ClassGap.ROAD_MISSING, place, Part.number(search.radiusMetres()))
              .sides(List.of(Side.of(network.folder()))));
      return false;
    }
    LinkClass linkClass = end.get().linkClass();
    if (linkClass.shared().isPresent()) {
      return true;
    }
    List<Side> side = List.of(Side.of(network.place(end.get())));
    evidence.gap(
        linkClass
            .inUse()
            .map(code -> Finding.of(ClassGap.CLASS_NOT_EXPLAINED, place).codeInUse(code))
            .orElseGet(() -> Finding.of(ClassGap.CLASS_MISSING, place))
            .sides(side));
    return false;
  }

  private static LinkClass.Shared shared(Optional<End> end) {
    return end.flatMap(e -> e.linkClass().shared()).orElseThrow();
  }

  private static Finding differs(
      List<Network> networks, List<Optional<End>> ends, ListedPoint point) {
    Side one = side(networks.get(0), ends.get(0));
    Side two = side(networks.get(1), ends.get(1));
    return Finding.of(ClassHint.CLASS_DIFFERS, Place.crossing(point)).sides(List.of(one, two));
  }

  private static Side side(Network network, Optional<End> end) {
    return Side.of(network.place(end.orElseThrow())).withSharedCode(shared(end).shown());
  }
}
