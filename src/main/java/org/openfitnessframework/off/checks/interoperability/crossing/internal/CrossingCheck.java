package org.openfitnessframework.off.checks.interoperability.crossing.internal;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.openfitnessframework.off.checks.interoperability.InteroperabilityChecksInfo;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.DataReader;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.DatasetView;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.InvalidData;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.ValidData;
import org.openfitnessframework.off.checks.interoperability.description.internal.InvalidDescription;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceLimits;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceWriter;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Finding;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.ShareCheck;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.model.ExecutionStatus;
import org.openfitnessframework.off.engine.spi.CheckContext;
import org.openfitnessframework.off.engine.spi.CheckResult;

/**
 * A check with one definition that looks at two networks at every crossing of a list. What cannot
 * be used gets the same answer from all of them, and only the first problem is reported.
 */
public abstract class CrossingCheck extends ShareCheck {

  private final List<String> details;

  /**
   * A check.
   *
   * @param name its name in the ids of check and definition
   * @param sha256 the digest of its definition document, which never changes
   * @param details the names of all numbers in its details
   */
  protected CrossingCheck(String name, String sha256, List<String> details) {
    super(name, InteroperabilityChecksInfo.VERSION, sha256);
    this.details = List.copyOf(details);
  }

  /**
   * Reads the parameters.
   *
   * @param parameters the parameters of the statement
   * @return the parameters; empty if the check cannot use them
   */
  protected abstract Optional<CrossingParameters> parameters(JsonObject parameters);

  /**
   * Compares the networks at every crossing.
   *
   * @param networks both, in the order of their folders
   * @param search the crossings
   * @param parameters the parameters
   * @param evidence receives what is met, the gaps and the hints
   * @return the share of crossings
   * @throws InterruptedException if the check was interrupted
   */
  protected abstract Share compare(
      List<Network> networks,
      CrossingSearch search,
      CrossingParameters parameters,
      EvidenceWriter evidence)
      throws InterruptedException;

  @Override
  public final CheckResult execute(CheckContext context) throws IOException, InterruptedException {
    Optional<EvidenceLimits> limits = EvidenceLimits.read(context.configuration());
    if (limits.isEmpty()) {
      return EvidenceLimits.invalidConfiguration(context);
    }
    Optional<CrossingParameters> parameters = parameters(context.parameters());
    if (parameters.isEmpty()) {
      return CheckResult.measurement(ExecutionStatus.ERROR)
          .withLimitations(List.of(CrossingParameters.PARAMETERS_INVALID));
    }
    CrossingList crossings = CrossingList.read(context, parameters.get().crossings());
    if (!crossings.problems().isEmpty()) {
      return noValue(context, limits.get(), CrossingList.CROSSINGS_UNUSABLE, crossings.problems());
    }
    LinkModel model =
        LinkModel.read(context, parameters.get().links(), parameters.get().codeList());
    if (!model.problems().isEmpty()) {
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
              model,
              valid.datasets());
    };
  }

  private static CheckResult noValue(
      CheckContext context, EvidenceLimits limits, String limitation, List<Finding> problems)
      throws IOException {
    return InvalidDescription.noValue(context, limits, limitation, problems, Optional.empty());
  }

  private CheckResult compare(
      CheckContext context,
      EvidenceLimits limits,
      CrossingParameters parameters,
      CrossingSearch search,
      LinkModel model,
      List<DatasetView> datasets)
      throws IOException, InterruptedException {
    EvidenceWriter evidence = new EvidenceWriter(limits);
    String modelId = parameters.links().id();
    List<DatasetView> withLinks =
        datasets.stream().filter(dataset -> Network.isIn(dataset, modelId)).toList();
    if (withLinks.size() != 2) {
      evidence.hint(Comparison.networksFound(modelId, withLinks.size()));
      hints(datasets, evidence);
      Map<String, Long> zeros = details.stream().collect(Collectors.toMap(name -> name, n -> 0L));
      return withoutValue(
          context,
          ExecutionStatus.INAPPLICABLE,
          Comparison.TWO_NETWORKS_NEEDED,
          new Share(0, 0, zeros),
          evidence);
    }
    List<Network> networks = new ArrayList<>();
    for (DatasetView dataset : withLinks) {
      networks.add(Network.read(dataset, model, search));
    }
    List<Finding> unsupported = Comparison.unsupported(networks);
    if (!unsupported.isEmpty()) {
      return noValue(context, limits, Comparison.REFERENCE_SYSTEM_NOT_SUPPORTED, unsupported);
    }
    Share share = compare(networks, search, parameters, evidence);
    hints(datasets, evidence);
    return result(context, share, evidence);
  }

  private static void hints(List<DatasetView> datasets, EvidenceWriter evidence) {
    for (DatasetView dataset : datasets) {
      dataset.hints().forEach(hint -> evidence.hint(hint.finding()));
    }
  }
}
