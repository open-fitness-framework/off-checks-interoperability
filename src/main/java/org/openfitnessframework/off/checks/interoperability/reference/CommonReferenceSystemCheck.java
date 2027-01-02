package org.openfitnessframework.off.checks.interoperability.reference;

import java.io.IOException;
import java.util.Map;
import java.util.Optional;
import org.openfitnessframework.off.checks.interoperability.InteroperabilityChecksInfo;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.DataReader;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.DatasetView;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.InvalidData;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.LocatedGeometry;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.ValidData;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceLimits;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceWriter;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Finding;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.FindingKind;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Part;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Place;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.ShareCheck;
import org.openfitnessframework.off.core.model.ExecutionStatus;
import org.openfitnessframework.off.engine.spi.CheckContext;
import org.openfitnessframework.off.engine.spi.CheckResult;

/**
 * Measures the share of geometries whose coordinates can be brought together in ETRS89, over one or
 * more datasets (PROJ-11). Every other geometry is a gap with its place. The rules are in the
 * definition document.
 */
public final class CommonReferenceSystemCheck extends ShareCheck {

  private static final String SHA_256 =
      "71bfb9bb230f1bd70bff59da37fe2b257dbbb2844c0c5d15edc8cd3c561a97ae";

  private enum Gap implements FindingKind {
    SYSTEM_NOT_SUPPORTED(
        "The geometry uses EPSG {number}, which cannot be brought into the common system."),
    SYSTEM_UNKNOWN("The geometry names no reference system, or one that is not recognised."),
    OUTSIDE_AREA(
        "At least one position of the geometry is outside the area in which its reference system"
            + " is used."),
    AXES_SWAPPED(
        "The two numbers of every position seem to be exchanged: only the other way round they are"
            + " in the area of the reference system.");

    private final String message;

    Gap(String message) {
      this.message = message;
    }

    @Override
    public String message() {
      return message;
    }
  }

  /** Creates the check; cheap and without side effects. */
  public CommonReferenceSystemCheck() {
    super("common-reference-system", InteroperabilityChecksInfo.VERSION, SHA_256);
  }

  @Override
  public CheckResult execute(CheckContext context) throws IOException, InterruptedException {
    Optional<EvidenceLimits> limits = EvidenceLimits.read(context.configuration());
    if (limits.isEmpty()) {
      return EvidenceLimits.invalidConfiguration(context);
    }
    return switch (DataReader.readWithPositions(context)) {
      case InvalidData invalid -> invalid.result(context, limits.get());
      case ValidData valid -> {
        EvidenceWriter evidence = new EvidenceWriter(limits.get());
        for (DatasetView dataset : valid.datasets()) {
          dataset.hints().forEach(hint -> evidence.hint(hint.finding()));
          dataset.positions((place, geometry) -> judge(place, geometry, evidence));
        }
        EvidenceWriter.Counts counts = evidence.counts();
        Share share =
            new Share(
                counts.met(),
                counts.total(),
                Map.of("geometries", counts.total(), "geometriesInCommonSystem", counts.met()));
        yield counts.total() == 0
            ? withoutValue(
                context, ExecutionStatus.INAPPLICABLE, NOTHING_TO_ASSESS, share, evidence)
            : result(context, share, evidence);
      }
    };
  }

  private static void judge(Place place, LocatedGeometry geometry, EvidenceWriter evidence) {
    switch (geometry.fit()) {
      case IN_AREA -> evidence.met();
      case NOT_READABLE -> evidence.notAssessable();
      case SYSTEM_NOT_SUPPORTED ->
          evidence.gap(
              Finding.of(
                  Gap.SYSTEM_NOT_SUPPORTED, place, Part.number(geometry.system().orElseThrow())));
      case SYSTEM_UNKNOWN -> evidence.gap(Finding.of(Gap.SYSTEM_UNKNOWN, place));
      case OUTSIDE_AREA -> evidence.gap(Finding.of(Gap.OUTSIDE_AREA, place));
      case AXES_SWAPPED -> evidence.gap(Finding.of(Gap.AXES_SWAPPED, place));
    }
  }
}
