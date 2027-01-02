package org.openfitnessframework.off.checks.interoperability.crossing;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.openfitnessframework.off.checks.interoperability.InteroperabilityChecksInfo;
import org.openfitnessframework.off.checks.interoperability.crossing.internal.Comparison;
import org.openfitnessframework.off.checks.interoperability.crossing.internal.CrossingList;
import org.openfitnessframework.off.checks.interoperability.crossing.internal.CrossingParameters;
import org.openfitnessframework.off.checks.interoperability.crossing.internal.CrossingSearch;
import org.openfitnessframework.off.checks.interoperability.crossing.internal.LinkModel;
import org.openfitnessframework.off.checks.interoperability.crossing.internal.Network;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.DataReader;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.DatasetView;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.InvalidData;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.LineRequest;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.ValidData;
import org.openfitnessframework.off.checks.interoperability.description.internal.InvalidDescription;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceLimits;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceWriter;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Finding;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.ShareCheck;
import org.openfitnessframework.off.core.model.ExecutionStatus;
import org.openfitnessframework.off.engine.spi.CheckContext;
import org.openfitnessframework.off.engine.spi.CheckResult;

/**
 * Measures at which share of agreed crossings the networks of two datasets meet: one end of each,
 * both connected with the rest of their network, and not farther apart than a tolerance (PROJ-12).
 * It names both networks alike and decides nothing.
 */
public final class ConnectedCrossingsCheck extends ShareCheck {

  private static final String SHA_256 =
      "8346f0efb603a6b65d6c233aa6272f615deb60a652719a8b0c3e461011ccb4bf";

  /** Creates the check; cheap and without side effects. */
  public ConnectedCrossingsCheck() {
    super("connected-crossings", InteroperabilityChecksInfo.VERSION, SHA_256);
  }

  @Override
  public CheckResult execute(CheckContext context) throws IOException, InterruptedException {
    Optional<EvidenceLimits> limits = EvidenceLimits.read(context.configuration());
    if (limits.isEmpty()) {
      return EvidenceLimits.invalidConfiguration(context);
    }
    Optional<CrossingParameters> parameters = CrossingParameters.read(context.parameters());
    if (parameters.isEmpty()) {
      return CheckResult.measurement(ExecutionStatus.ERROR)
          .withLimitations(List.of(CrossingParameters.PARAMETERS_INVALID));
    }
    CrossingList crossings = CrossingList.read(context, parameters.get().crossings());
    if (!crossings.problems().isEmpty()) {
      return noValue(context, limits.get(), CrossingList.CROSSINGS_UNUSABLE, crossings.problems());
    }
    LinkModel model = LinkModel.read(context, parameters.get().links());
    if (model.request().isEmpty()) {
      return noValue(context, limits.get(), LinkModel.MODEL_UNUSABLE, model.problems());
    }
    return switch (DataReader.readWithPositions(context)) {
      case InvalidData invalid -> invalid.result(context, limits.get());
      case ValidData valid ->
          compare(
              context,
              limits.get(),
              parameters.get(),
              new CrossingSearch(crossings.points(), parameters.get().searchRadiusMetres()),
              model.request().get(),
              valid.datasets());
    };
  }

  private static CheckResult noValue(
      CheckContext context, EvidenceLimits limits, String limitation, List<Finding> problems)
      throws IOException {
    return InvalidDescription.noValue(context, limits, limitation, problems, Optional.empty());
  }

  private static CheckResult compare(
      CheckContext context,
      EvidenceLimits limits,
      CrossingParameters parameters,
      CrossingSearch search,
      LineRequest links,
      List<DatasetView> datasets)
      throws IOException, InterruptedException {
    EvidenceWriter evidence = new EvidenceWriter(limits);
    List<DatasetView> withLinks =
        datasets.stream().filter(dataset -> Network.isIn(dataset, links)).toList();
    if (withLinks.size() != 2) {
      evidence.hint(Comparison.networksFound(links, withLinks.size()));
      hints(datasets, evidence);
      return withoutValue(
          context,
          ExecutionStatus.INAPPLICABLE,
          Comparison.TWO_NETWORKS_NEEDED,
          share(evidence),
          evidence);
    }
    List<Network> networks = new ArrayList<>();
    for (DatasetView dataset : withLinks) {
      networks.add(Network.read(dataset, links, search));
    }
    List<Finding> unsupported = Comparison.unsupported(networks);
    if (!unsupported.isEmpty()) {
      return noValue(context, limits, Comparison.REFERENCE_SYSTEM_NOT_SUPPORTED, unsupported);
    }
    Comparison.run(networks, search, parameters, evidence);
    hints(datasets, evidence);
    return result(context, share(evidence), evidence);
  }

  private static void hints(List<DatasetView> datasets, EvidenceWriter evidence) {
    for (DatasetView dataset : datasets) {
      dataset.hints().forEach(hint -> evidence.hint(hint.finding()));
    }
  }

  private static Share share(EvidenceWriter evidence) {
    EvidenceWriter.Counts counts = evidence.counts();
    return new Share(
        counts.met(),
        counts.total(),
        Map.of("connectedCrossings", counts.met(), "crossings", counts.total()));
  }
}
