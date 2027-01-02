package org.openfitnessframework.off.checks.interoperability.crossing;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.openfitnessframework.off.checks.interoperability.crossing.internal.ClassComparison;
import org.openfitnessframework.off.checks.interoperability.crossing.internal.CrossingCheck;
import org.openfitnessframework.off.checks.interoperability.crossing.internal.CrossingParameters;
import org.openfitnessframework.off.checks.interoperability.crossing.internal.CrossingSearch;
import org.openfitnessframework.off.checks.interoperability.crossing.internal.Network;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceWriter;
import org.openfitnessframework.off.core.json.JsonObject;

/**
 * Measures at which share of agreed crossings the classes of the links on both sides have a shared
 * meaning (PROJ-13). They need not be the same. It names both networks alike and decides nothing.
 */
public final class ComparableCrossingClassesCheck extends CrossingCheck {

  private static final String COMPARABLE = "comparableCrossings";
  private static final String ALL = "crossings";
  private static final String EQUAL = "equalClassCrossings";

  /** Creates the check; cheap and without side effects. */
  public ComparableCrossingClassesCheck() {
    super(
        "comparable-crossing-classes",
        "f1e4314d4e3d110b5496db9601c506d8172978ae9c0a69b7b1e6a14751e1777c",
        List.of(COMPARABLE, ALL, EQUAL));
  }

  @Override
  protected Optional<CrossingParameters> parameters(JsonObject parameters) {
    return CrossingParameters.withCodeList(parameters);
  }

  /** The value counts crossings, not the gaps of the evidence: a crossing may have two. */
  @Override
  protected Share compare(
      List<Network> networks,
      CrossingSearch search,
      CrossingParameters parameters,
      EvidenceWriter evidence)
      throws InterruptedException {
    ClassComparison.Numbers numbers = ClassComparison.run(networks, search, evidence);
    long all = search.size();
    return new Share(
        numbers.comparable(),
        all,
        Map.of(COMPARABLE, numbers.comparable(), ALL, all, EQUAL, numbers.equal()));
  }
}
