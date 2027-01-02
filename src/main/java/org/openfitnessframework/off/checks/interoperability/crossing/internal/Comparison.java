package org.openfitnessframework.off.checks.interoperability.crossing.internal;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.openfitnessframework.off.checks.interoperability.crossing.internal.Network.End;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceWriter;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Finding;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Part;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Place;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Side;

/**
 * Compares two networks at every crossing of a list. Both are treated alike: in the other order,
 * only the order of the sides changes.
 */
public final class Comparison {

  /** The limitation of a result when links cannot be brought into the common system. */
  static final String REFERENCE_SYSTEM_NOT_SUPPORTED = "REFERENCE_SYSTEM_NOT_SUPPORTED";

  /** The limitation of a result when not exactly two datasets have links. */
  static final String TWO_NETWORKS_NEEDED = "TWO_NETWORKS_NEEDED";

  /** One end of each network, and how far they are apart in metres. */
  record Pair(End one, End two, double distance) {

    /** What decides between two pairs at the same distance, the same for both orders. */
    private double toCrossing() {
      return one.toCrossing() + two.toCrossing();
    }

    private String addresses() {
      return Stream.of(one.object().text(), two.object().text()).sorted().toList().toString();
    }
  }

  private static final Comparator<Pair> NEAREST =
      Comparator.comparingDouble(Pair::distance)
          .thenComparingDouble(Pair::toCrossing)
          .thenComparing(Pair::addresses);

  private final Network one;
  private final Network two;
  private final CrossingSearch search;
  private final CrossingParameters parameters;
  private final EvidenceWriter evidence;

  private Comparison(
      List<Network> networks,
      CrossingSearch search,
      CrossingParameters parameters,
      EvidenceWriter evidence) {
    this.one = networks.get(0);
    this.two = networks.get(1);
    this.search = search;
    this.parameters = parameters;
    this.evidence = evidence;
  }

  /**
   * The links that cannot be compared because of their reference system.
   *
   * @param networks the networks
   * @return one finding for each object type and system, empty if all can be compared
   */
  static List<Finding> unsupported(List<Network> networks) {
    List<Finding> findings = new ArrayList<>();
    for (Network network : networks) {
      network
          .unsupported()
          .forEach((links, number) -> {
            Place place = network.place(links.type());
            Finding finding =
                links.system().isPresent()
                    ? Finding.of(
                        SystemProblem.NOT_SUPPORTED, place, Part.number(links.system().getAsInt()))
                    : Finding.of(SystemProblem.UNKNOWN, place);
            findings.add(finding.measured(BigDecimal.valueOf(number)));
          });
    }
    return findings;
  }

  /**
   * What the evidence says when there are not two networks.
   *
   * @param model the address of the model of the links
   * @param number how many datasets have such links
   * @return the hint
   */
  static Finding networksFound(String model, int number) {
    return Finding.of(CrossingHint.NETWORKS_FOUND, Place.ofType(model))
        .measured(BigDecimal.valueOf(number));
  }

  /**
   * Compares two networks.
   *
   * @param networks both, in the order of their folders
   * @param search the crossings
   * @param parameters the tolerance and the search radius
   * @param evidence receives every crossing, as met or as a gap, and the hints
   * @throws InterruptedException if the check was interrupted
   */
  public static void run(
      List<Network> networks,
      CrossingSearch search,
      CrossingParameters parameters,
      EvidenceWriter evidence)
      throws InterruptedException {
    Comparison comparison = new Comparison(networks, search, parameters, evidence);
    for (int i = 0; i < search.points().size(); i++) {
      comparison.compare(i);
    }
    networks.forEach(network -> hints(network, evidence));
  }

  /** What people should know about a network, whatever is compared. */
  static void hints(Network network, EvidenceWriter evidence) {
    if (network.separateParts() > 0) {
      evidence.hint(
          Finding.of(CrossingHint.SEPARATE_PARTS, network.folder())
              .measured(BigDecimal.valueOf(network.separateParts())));
    }
    Place first = network.firstWithoutEnds();
    if (first != null) {
      evidence.hint(
          Finding.of(CrossingHint.LINE_WITHOUT_ENDS, first)
              .measured(BigDecimal.valueOf(network.withoutEnds())));
    }
  }

  private void compare(int crossing) throws InterruptedException {
    List<Network> both = List.of(one, two);
    Place place = Place.crossing(search.points().get(crossing));
    List<Side> sides =
        both.stream()
            .filter(n -> n.ends(crossing).isEmpty())
            .map(n -> Side.of(n.folder()))
            .toList();
    if (!sides.isEmpty()) {
      Part radius = Part.number(parameters.searchRadiusMetres());
      evidence.gap(Finding.of(CrossingGap.ROAD_MISSING, place, radius).sides(sides));
      return;
    }
    sides =
        both.stream()
            .filter(n -> n.ends(crossing).stream().noneMatch(n::isOnMainNetwork))
            .map(n -> separate(n, crossing))
            .toList();
    if (!sides.isEmpty()) {
      evidence.gap(Finding.of(CrossingGap.NOT_ON_MAIN_NETWORK, place).sides(sides));
      return;
    }
    Pair nearest = nearestOnMainNetworks(one, two, crossing).orElseThrow();
    if (CrossingSearch.millimetres(nearest.distance()) <= parameters.toleranceMetres() * 1_000L) {
      evidence.met();
      return;
    }
    evidence.gap(
        Finding.of(CrossingGap.TOO_FAR_APART, place, Part.number(parameters.toleranceMetres()))
            .measured(shown(nearest.distance()))
            .sides(List.of(Side.of(one.place(nearest.one())), Side.of(two.place(nearest.two())))));
  }

  /** With two decimals, but never one that looks like the tolerance. */
  private BigDecimal shown(double distance) {
    BigDecimal centimetre = new BigDecimal("0.01");
    return BigDecimal.valueOf(distance)
        .setScale(2, RoundingMode.HALF_UP)
        .max(BigDecimal.valueOf(parameters.toleranceMetres()).add(centimetre));
  }

  private static Side separate(Network network, int crossing) {
    End nearest = nearestToCrossing(network.ends(crossing)).orElseThrow();
    return Side.of(network.place(nearest)).inPartOf(network.linksInPart(nearest));
  }

  /** The end nearest to its crossing; of several at the same distance the first. */
  static Optional<End> nearestToCrossing(List<End> ends) {
    return ends.stream().min(Comparator.comparingDouble(End::toCrossing));
  }

  /** The nearest two ends at a crossing, both on their main networks; empty if one has none. */
  static Optional<Pair> nearestOnMainNetworks(Network one, Network two, int crossing)
      throws InterruptedException {
    return nearest(onMainNetwork(one, crossing), onMainNetwork(two, crossing));
  }

  /** The ends at a crossing that are on the main network, from south to north. */
  private static List<End> onMainNetwork(Network network, int crossing) {
    return network.ends(crossing).stream()
        .filter(network::isOnMainNetwork)
        .sorted(Comparator.comparingDouble(e -> e.position().latitude()))
        .toList();
  }

  /**
   * The nearest pair of ends, both lists sorted by latitude. Only pairs are looked at whose
   * latitudes alone do not put them farther apart than the best one so far.
   */
  private static Optional<Pair> nearest(List<End> ones, List<End> twos)
      throws InterruptedException {
    Pair best = null;
    int from = 0;
    for (End end : ones) {
      if (Thread.interrupted()) {
        throw new InterruptedException("comparing was interrupted");
      }
      while (from < twos.size() && isBeyond(end, twos.get(from), best)) {
        from++;
      }
      for (int i = from; i < twos.size() && !isBeyond(twos.get(i), end, best); i++) {
        End other = twos.get(i);
        Pair pair = new Pair(end, other, end.position().distance(other.position()));
        best = best == null || NEAREST.compare(pair, best) < 0 ? pair : best;
      }
    }
    return Optional.ofNullable(best);
  }

  /** Whether one end is so far north of another that they cannot be a nearer pair. */
  private static boolean isBeyond(End north, End south, @Nullable Pair best) {
    double metres =
        (north.position().latitude() - south.position().latitude())
            * CrossingSearch.METRES_PER_DEGREE;
    return best != null && metres > best.distance();
  }
}
