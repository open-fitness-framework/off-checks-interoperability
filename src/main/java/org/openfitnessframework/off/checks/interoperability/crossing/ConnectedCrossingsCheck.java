package org.openfitnessframework.off.checks.interoperability.crossing;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.openfitnessframework.off.checks.interoperability.crossing.internal.Comparison;
import org.openfitnessframework.off.checks.interoperability.crossing.internal.CrossingCheck;
import org.openfitnessframework.off.checks.interoperability.crossing.internal.CrossingParameters;
import org.openfitnessframework.off.checks.interoperability.crossing.internal.CrossingSearch;
import org.openfitnessframework.off.checks.interoperability.crossing.internal.Network;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceWriter;
import org.openfitnessframework.off.core.json.JsonObject;

/**
 * Measures at which share of agreed crossings the networks of two datasets meet: one end of each,
 * both connected with the rest of their network, and not farther apart than a tolerance (PROJ-12).
 * It names both networks alike and decides nothing.
 */
public final class ConnectedCrossingsCheck extends CrossingCheck {

  private static final String CONNECTED = "connectedCrossings";
  private static final String ALL = "crossings";

  /** Creates the check; cheap and without side effects. */
  public ConnectedCrossingsCheck() {
    super(
        "connected-crossings",
        "8346f0efb603a6b65d6c233aa6272f615deb60a652719a8b0c3e461011ccb4bf",
        List.of(CONNECTED, ALL));
  }

  @Override
  protected Optional<CrossingParameters> parameters(JsonObject parameters) {
    return CrossingParameters.withTolerance(parameters);
  }

  @Override
  protected Share compare(
      List<Network> networks,
      CrossingSearch search,
      CrossingParameters parameters,
      EvidenceWriter evidence)
      throws InterruptedException {
    Comparison.run(networks, search, parameters, evidence);
    EvidenceWriter.Counts counts = evidence.counts();
    return new Share(
        counts.met(), counts.total(), Map.of(CONNECTED, counts.met(), ALL, counts.total()));
  }
}
