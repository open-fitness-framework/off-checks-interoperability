package org.openfitnessframework.off.checks.interoperability.identifier;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import org.jspecify.annotations.Nullable;
import org.openfitnessframework.off.checks.interoperability.InteroperabilityChecksInfo;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.DataReader;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.DatasetView;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.InvalidData;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.ValidData;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceLimits;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceWriter;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.JsonString;
import org.openfitnessframework.off.core.json.JsonValue;
import org.openfitnessframework.off.core.model.ArtifactRef;
import org.openfitnessframework.off.core.model.Digest;
import org.openfitnessframework.off.core.model.ExecutionStatus;
import org.openfitnessframework.off.core.value.TypedValue;
import org.openfitnessframework.off.core.value.ValueType;
import org.openfitnessframework.off.engine.spi.Check;
import org.openfitnessframework.off.engine.spi.CheckContext;
import org.openfitnessframework.off.engine.spi.CheckResult;

/** What both checks of identifiers have in common: everything but the measurement itself. */
abstract class IdentifierCheck implements Check {

  /** The limitation of a result without a value because there was nothing to measure. */
  static final String NOTHING_TO_ASSESS = "NOTHING_TO_ASSESS";

  private static final String UNITLESS = "http://qudt.org/vocab/unit/UNITLESS";

  private final String name;
  private final ArtifactRef definition;

  /**
   * A check with one definition in version 0.1.
   *
   * @param name the last part of the ids of check and definition
   * @param sha256 the digest of the definition document
   */
  IdentifierCheck(String name, String sha256) {
    this.name = name;
    this.definition =
        new ArtifactRef(
            "https://open-fitness-framework.org/defs/" + name + "/0.1",
            new Digest(Digest.SHA_256, sha256));
  }

  @Override
  public String id() {
    return "https://open-fitness-framework.org/ofe/checks/" + name;
  }

  @Override
  public String version() {
    return InteroperabilityChecksInfo.VERSION;
  }

  @Override
  public Set<ArtifactRef> definitions() {
    return Set.of(definition);
  }

  @Override
  public @Nullable InputStream openDefinition(ArtifactRef ref) {
    return definition.equals(ref)
        ? IdentifierCheck.class.getResourceAsStream("/definitions/" + name + "-0.1.json")
        : null;
  }

  @Override
  public CheckResult execute(CheckContext context) throws IOException, InterruptedException {
    Optional<EvidenceLimits> limits = EvidenceLimits.read(context.configuration());
    if (limits.isEmpty()) {
      return EvidenceLimits.invalidConfiguration(context);
    }
    return switch (DataReader.read(context)) {
      case InvalidData invalid -> invalid.result(context, limits.get());
      case ValidData valid -> result(context, valid, new EvidenceWriter(limits.get()));
    };
  }

  private CheckResult result(CheckContext context, ValidData data, EvidenceWriter evidence)
      throws IOException, InterruptedException {
    Map<String, JsonValue> details = new TreeMap<>();
    measure(data.datasets(), evidence)
        .forEach((name, number) -> details.put(name, new JsonString(Long.toString(number))));
    for (DatasetView dataset : data.datasets()) {
      dataset.hints().forEach(h -> evidence.hint(h.finding()));
    }
    EvidenceWriter.Counts counts = evidence.counts();
    CheckResult.Measurement result =
        counts.total() == 0
            ? CheckResult.measurement(ExecutionStatus.INAPPLICABLE)
                .withLimitations(List.of(NOTHING_TO_ASSESS))
            : CheckResult.completed(new TypedValue(ValueType.DECIMAL, counts.share(), UNITLESS));
    return result
        .withDetails(new JsonObject(details))
        .withEvidence(List.of(evidence.write(context)));
  }

  /**
   * Measures all datasets together. The value is the share of what the evidence counts as met.
   *
   * @param datasets the datasets
   * @param evidence receives what is met and every gap
   * @return the counts for the details, by name
   */
  abstract Map<String, Long> measure(List<DatasetView> datasets, EvidenceWriter evidence)
      throws IOException, InterruptedException;
}
