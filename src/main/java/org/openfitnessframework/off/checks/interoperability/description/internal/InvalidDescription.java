package org.openfitnessframework.off.checks.interoperability.description.internal;

import java.io.IOException;
import java.util.List;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceLimits;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceWriter;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Finding;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.FindingKind;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Part;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Place;
import org.openfitnessframework.off.core.model.ExecutionStatus;
import org.openfitnessframework.off.core.model.RecordKind;
import org.openfitnessframework.off.core.model.ResultReason;
import org.openfitnessframework.off.engine.spi.CheckContext;
import org.openfitnessframework.off.engine.spi.CheckResult;

/**
 * The mistakes in the descriptions of a snapshot.
 *
 * @param errors the first 100 errors, at least one, in the order of files and places
 * @param more whether there are more errors than these
 */
public record InvalidDescription(List<DescriptionError> errors, boolean more)
    implements DescriptionResult {

  /** The limitation of a result when a description is not valid. */
  public static final String DESCRIPTION_INVALID = "DESCRIPTION_INVALID";

  private enum Hint implements FindingKind {
    MORE_ERRORS("Only the first {number} errors are listed; there are more.");

    private final String message;

    Hint(String message) {
      this.message = message;
    }

    @Override
    public String message() {
      return message;
    }
  }

  /** Copies the list. */
  public InvalidDescription {
    errors = List.copyOf(errors);
  }

  /**
   * The result of every check that needs the description: no value, {@link #DESCRIPTION_INVALID} as
   * its limitation, and an evidence file that lists the errors as gaps.
   *
   * @param context the input of the check
   * @param limits how much the evidence lists
   * @return {@code earl:cantTell} with {@code INCONCLUSIVE} for a test, {@code inconclusive} for a
   *     measurement
   * @throws IOException if the evidence cannot be written; the check lets it pass
   */
  public CheckResult result(CheckContext context, EvidenceLimits limits) throws IOException {
    EvidenceWriter evidence = new EvidenceWriter(limits);
    errors.forEach(error -> evidence.gap(error.finding()));
    if (more) {
      DescriptionError last = errors.getLast();
      evidence.hint(
          Finding.of(Hint.MORE_ERRORS, Place.file(last.file()), Part.number(errors.size())));
    }
    List<String> limitation = List.of(DESCRIPTION_INVALID);
    return context.definition().kind() == RecordKind.TEST
        ? CheckResult.cantTell(ResultReason.INCONCLUSIVE)
            .withLimitations(limitation)
            .withEvidence(List.of(evidence.write(context)))
        : CheckResult.measurement(ExecutionStatus.INCONCLUSIVE)
            .withLimitations(limitation)
            .withEvidence(List.of(evidence.write(context)));
  }
}
