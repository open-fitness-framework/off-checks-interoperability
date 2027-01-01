package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import org.openfitnessframework.off.checks.interoperability.description.internal.InvalidDescription;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceLimits;
import org.openfitnessframework.off.engine.spi.CheckContext;
import org.openfitnessframework.off.engine.spi.CheckResult;

/**
 * Why no dataset of a snapshot is offered to a check.
 *
 * @param errors the first 100 errors, at least one, in the order of files and places
 * @param more whether there are more errors than these
 * @param limitation {@link #DATASET_UNREADABLE} if at least one cause is a data file, otherwise
 *     {@link #DESCRIPTION_INVALID}
 */
public record InvalidData(List<DataError> errors, boolean more, String limitation)
    implements DataResult {

  /** The limitation of a result when a data file cannot be read. */
  public static final String DATASET_UNREADABLE = "DATASET_UNREADABLE";

  /** The limitation of a result when the description is the cause. */
  public static final String DESCRIPTION_INVALID = InvalidDescription.DESCRIPTION_INVALID;

  /** Copies the list. */
  public InvalidData {
    errors = List.copyOf(errors);
  }

  /**
   * The result of every check that needs the data: no value, one limitation, and an evidence file
   * that lists the errors as gaps.
   *
   * @param context the input of the check
   * @param limits how much the evidence lists
   * @return {@code earl:cantTell} with {@code INCONCLUSIVE} for a test, {@code inconclusive} for a
   *     measurement
   * @throws IOException if the evidence cannot be written; the check lets it pass
   */
  public CheckResult result(CheckContext context, EvidenceLimits limits) throws IOException {
    return InvalidDescription.noValue(
        context,
        limits,
        limitation,
        errors.stream().map(DataError::finding).toList(),
        more ? Optional.of(errors.getLast().file()) : Optional.empty());
  }
}
