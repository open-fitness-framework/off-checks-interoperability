package org.openfitnessframework.off.checks.interoperability.documentation.internal;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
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

/** A check with one definition that measures which share of something is explained. */
public abstract class DocumentationCheck implements Check {

  /** The limitation of a result when there is nothing to measure. */
  public static final String NOTHING_TO_ASSESS = "NOTHING_TO_ASSESS";

  private static final String ROOT = "https://open-fitness-framework.org/";
  private static final String VERSION = "0.1";
  private static final String UNIT = "http://qudt.org/vocab/unit/UNITLESS";

  /** Decimal places of a share; more are cut off. */
  private static final int PLACES = 12;

  private final String name;
  private final ArtifactRef definition;

  /**
   * A check.
   *
   * @param name its name in the ids of check and definition
   * @param sha256 the digest of its definition document, which never changes
   */
  protected DocumentationCheck(String name, String sha256) {
    this.name = name;
    this.definition =
        new ArtifactRef(ROOT + "defs/" + name + "/" + VERSION, new Digest(Digest.SHA_256, sha256));
  }

  /**
   * Counts what is explained and adds all gaps and hints to the evidence.
   *
   * @param datasets all datasets of the snapshot
   * @param evidence the evidence
   * @return the counts
   */
  protected abstract Share measure(List<DatasetView> datasets, EvidenceWriter evidence);

  /**
   * A share and the numbers behind it.
   *
   * @param explained how many are explained
   * @param all how many there are
   * @param details all numbers of the result, by name
   */
  protected record Share(long explained, long all, Map<String, Long> details) {

    String value() {
      return BigDecimal.valueOf(explained)
          .divide(BigDecimal.valueOf(all), PLACES, RoundingMode.DOWN)
          .stripTrailingZeros()
          .toPlainString();
    }

    JsonObject json() {
      Map<String, JsonValue> members = new LinkedHashMap<>();
      details.forEach((key, number) -> members.put(key, new JsonString(Long.toString(number))));
      return new JsonObject(members);
    }
  }

  @Override
  public final String id() {
    return ROOT + "ofe/checks/" + name;
  }

  @Override
  public final String version() {
    return InteroperabilityChecksInfo.VERSION;
  }

  @Override
  public final Set<ArtifactRef> definitions() {
    return Set.of(definition);
  }

  @Override
  public final @Nullable InputStream openDefinition(ArtifactRef ref) {
    ClassLoader loader = getClass().getClassLoader();
    return loader == null || !definition.equals(ref)
        ? null
        : loader.getResourceAsStream("definitions/" + name + "-" + VERSION + ".json");
  }

  @Override
  public final CheckResult execute(CheckContext context) throws IOException, InterruptedException {
    Optional<EvidenceLimits> limits = EvidenceLimits.read(context.configuration());
    if (limits.isEmpty()) {
      return EvidenceLimits.invalidConfiguration(context);
    }
    return switch (DataReader.read(context)) {
      case InvalidData invalid -> invalid.result(context, limits.get());
      case ValidData valid -> result(context, valid.datasets(), new EvidenceWriter(limits.get()));
    };
  }

  private CheckResult result(
      CheckContext context, List<DatasetView> datasets, EvidenceWriter evidence)
      throws IOException {
    for (DatasetView dataset : datasets) {
      dataset.hints().forEach(hint -> evidence.hint(hint.finding()));
    }
    Share share = measure(datasets, evidence);
    CheckResult.Measurement result =
        share.all() == 0
            ? CheckResult.measurement(ExecutionStatus.INCONCLUSIVE)
                .withLimitations(List.of(NOTHING_TO_ASSESS))
            : CheckResult.completed(new TypedValue(ValueType.DECIMAL, share.value(), UNIT));
    return result.withDetails(share.json()).withEvidence(List.of(evidence.write(context)));
  }
}
