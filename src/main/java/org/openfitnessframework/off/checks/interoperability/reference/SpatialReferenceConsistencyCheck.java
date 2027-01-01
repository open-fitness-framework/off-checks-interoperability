package org.openfitnessframework.off.checks.interoperability.reference;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.openfitnessframework.off.checks.interoperability.InteroperabilityChecksInfo;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.DataReader;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.DatasetView;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.InvalidData;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.ValidData;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceLimits;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceWriter;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Finding;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.FindingKind;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Part;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Place;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.JsonString;
import org.openfitnessframework.off.core.model.ArtifactRef;
import org.openfitnessframework.off.core.model.Digest;
import org.openfitnessframework.off.core.model.ExecutionStatus;
import org.openfitnessframework.off.core.value.TypedValue;
import org.openfitnessframework.off.core.value.ValueType;
import org.openfitnessframework.off.engine.spi.Check;
import org.openfitnessframework.off.engine.spi.CheckContext;
import org.openfitnessframework.off.engine.spi.CheckResult;

/**
 * Measures the share of geometries that use the coordinate reference system which the dataset
 * description states (PROJ-7). Every other geometry is a gap with its place. The rules are in the
 * definition document.
 */
public final class SpatialReferenceConsistencyCheck implements Check {

  /** The check id. */
  public static final String CHECK_ID =
      "https://open-fitness-framework.org/ofe/checks/spatial-reference-consistency";

  /** The definition this check implements; its document never changes once released. */
  public static final ArtifactRef DEFINITION =
      new ArtifactRef(
          "https://open-fitness-framework.org/defs/spatial-reference-consistency/0.1",
          new Digest(
              Digest.SHA_256, "5b0fdad4918105f047404e9f1f2e2c5d9f96257863c5d55bfa668e425a4f7a05"));

  /** The limitation of a result when no dataset has a geometry. */
  public static final String NOTHING_TO_ASSESS = "NOTHING_TO_ASSESS";

  private static final String DEFINITION_PATH =
      "definitions/spatial-reference-consistency-0.1.json";
  private static final String UNIT = "http://qudt.org/vocab/unit/UNITLESS";
  private static final int DECIMAL_PLACES = 12;

  private enum Kind implements FindingKind {
    CRS_NOT_STATED(
        "The description does not state a reference system; no geometry can be compared with it."),
    CRS_DIFFERENT("The description states EPSG {number}, the geometry uses EPSG {number}."),
    CRS_DIFFERENT_FROM_NO_CODE(
        "The number in the description is no EPSG code; the geometry uses EPSG {number}."),
    CRS_UNKNOWN("The geometry names no reference system, or one that is not recognised.");

    private final String message;

    Kind(String message) {
      this.message = message;
    }

    @Override
    public String code() {
      return this == CRS_DIFFERENT_FROM_NO_CODE ? CRS_DIFFERENT.name() : name();
    }

    @Override
    public String message() {
      return message;
    }
  }

  /** Creates the check; cheap and without side effects. */
  public SpatialReferenceConsistencyCheck() {}

  @Override
  public String id() {
    return CHECK_ID;
  }

  @Override
  public String version() {
    return InteroperabilityChecksInfo.VERSION;
  }

  @Override
  public Set<ArtifactRef> definitions() {
    return Set.of(DEFINITION);
  }

  @Override
  public @Nullable InputStream openDefinition(ArtifactRef definition) {
    ClassLoader loader = SpatialReferenceConsistencyCheck.class.getClassLoader();
    return loader == null || !DEFINITION.equals(definition)
        ? null
        : loader.getResourceAsStream(DEFINITION_PATH);
  }

  @Override
  public CheckResult execute(CheckContext context) throws IOException, InterruptedException {
    Optional<EvidenceLimits> limits = EvidenceLimits.read(context.configuration());
    if (limits.isEmpty()) {
      return EvidenceLimits.invalidConfiguration(context);
    }
    return switch (DataReader.read(context)) {
      case InvalidData invalid -> invalid.result(context, limits.get());
      case ValidData valid -> {
        EvidenceWriter evidence = new EvidenceWriter(limits.get());
        for (DatasetView dataset : valid.datasets()) {
          dataset.hints().forEach(h -> evidence.hint(h.finding()));
          compare(dataset, evidence);
        }
        yield result(evidence.counts())
            .withDetails(details(evidence.counts()))
            .withEvidence(List.of(evidence.write(context)));
      }
    };
  }

  private static void compare(DatasetView dataset, EvidenceWriter evidence)
      throws IOException, InterruptedException {
    if (dataset.description().crs().isEmpty()) {
      long[] geometries = {0};
      dataset.geometries((place, systems) -> geometries[0]++);
      if (geometries[0] > 0) {
        Place description = Place.file(dataset.description().file()).pointer("");
        evidence.gap(Finding.of(Kind.CRS_NOT_STATED, description), geometries[0]);
      }
      return;
    }
    OptionalInt stated = dataset.statedSystem();
    dataset.geometries((place, systems) -> {
      if (stated.isPresent() && systems.equals(List.of(stated))) {
        evidence.met();
      } else {
        evidence.gap(gap(place, stated, systems));
      }
    });
  }

  /** The gap of a geometry of which at least a part does not use the stated system. */
  private static Finding gap(Place place, OptionalInt stated, List<OptionalInt> systems) {
    OptionalInt other =
        systems.stream()
            .filter(s -> s.isPresent() && !s.equals(stated))
            .findFirst()
            .orElse(OptionalInt.empty());
    if (other.isEmpty()) {
      return Finding.of(Kind.CRS_UNKNOWN, place);
    }
    Part found = Part.number(other.getAsInt());
    return stated.isPresent()
        ? Finding.of(Kind.CRS_DIFFERENT, place, Part.number(stated.getAsInt()), found)
        : Finding.of(Kind.CRS_DIFFERENT_FROM_NO_CODE, place, found);
  }

  private static CheckResult.Measurement result(EvidenceWriter.Counts counts) {
    if (counts.total() == 0) {
      return CheckResult.measurement(ExecutionStatus.INAPPLICABLE)
          .withLimitations(List.of(NOTHING_TO_ASSESS));
    }
    BigDecimal share =
        BigDecimal.valueOf(counts.met())
            .divide(BigDecimal.valueOf(counts.total()), DECIMAL_PLACES, RoundingMode.DOWN)
            .stripTrailingZeros();
    return CheckResult.completed(new TypedValue(ValueType.DECIMAL, share.toPlainString(), UNIT));
  }

  private static JsonObject details(EvidenceWriter.Counts counts) {
    return new JsonObject(
        Map.of(
            "geometries", new JsonString(Long.toString(counts.total())),
            "geometriesInStatedSystem", new JsonString(Long.toString(counts.met()))));
  }
}
