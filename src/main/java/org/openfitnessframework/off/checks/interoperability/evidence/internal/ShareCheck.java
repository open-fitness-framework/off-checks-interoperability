package org.openfitnessframework.off.checks.interoperability.evidence.internal;

import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;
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

/** The frame of a check with one definition whose value is a share. */
public abstract class ShareCheck implements Check {

  /** The limitation of a result when there is nothing to measure. */
  public static final String NOTHING_TO_ASSESS = "NOTHING_TO_ASSESS";

  private static final String ROOT = "https://open-fitness-framework.org/";
  private static final String VERSION = "0.1";
  private static final String UNIT = "http://qudt.org/vocab/unit/UNITLESS";

  private final String name;
  private final String version;
  private final ArtifactRef definition;

  /**
   * A check.
   *
   * @param name its name in the ids of check and definition
   * @param version the version of the check, that of the plug-in
   * @param sha256 the digest of its definition document, which never changes
   */
  protected ShareCheck(String name, String version, String sha256) {
    this.name = name;
    this.version = version;
    this.definition =
        new ArtifactRef(ROOT + "defs/" + name + "/" + VERSION, new Digest(Digest.SHA_256, sha256));
  }

  /**
   * A share and the numbers behind it.
   *
   * @param part how many meet the definition
   * @param all how many there are
   * @param details all numbers of the result, by name
   */
  public record Share(long part, long all, Map<String, Long> details) {

    String value() {
      return new EvidenceWriter.Counts(all, part, 0).share();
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
    return version;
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

  /**
   * The result of a share, with its details and the evidence.
   *
   * @param context the input of the check
   * @param share the share; of nothing it has no value
   * @param evidence the evidence with all gaps and hints
   * @return the value, or {@link #NOTHING_TO_ASSESS}
   * @throws IOException if the evidence cannot be written; the check lets it pass
   */
  protected static CheckResult result(CheckContext context, Share share, EvidenceWriter evidence)
      throws IOException {
    return share.all() == 0
        ? withoutValue(context, ExecutionStatus.INCONCLUSIVE, NOTHING_TO_ASSESS, share, evidence)
        : complete(
            context,
            CheckResult.completed(new TypedValue(ValueType.DECIMAL, share.value(), UNIT)),
            share,
            evidence);
  }

  /**
   * The result when there is no share to give.
   *
   * @param context the input of the check
   * @param status the status that the definition states for this case
   * @param limitation the code that says why
   * @param share the numbers for the details
   * @param evidence the evidence
   * @return the result without a value
   * @throws IOException if the evidence cannot be written; the check lets it pass
   */
  protected static CheckResult withoutValue(
      CheckContext context,
      ExecutionStatus status,
      String limitation,
      Share share,
      EvidenceWriter evidence)
      throws IOException {
    return complete(
        context,
        CheckResult.measurement(status).withLimitations(List.of(limitation)),
        share,
        evidence);
  }

  private static CheckResult complete(
      CheckContext context, CheckResult.Measurement result, Share share, EvidenceWriter evidence)
      throws IOException {
    return result.withDetails(share.json()).withEvidence(List.of(evidence.write(context)));
  }
}
