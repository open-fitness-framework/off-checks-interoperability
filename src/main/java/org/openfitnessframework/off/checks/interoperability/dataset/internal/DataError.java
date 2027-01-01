package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.util.Optional;
import java.util.OptionalInt;
import org.openfitnessframework.off.checks.interoperability.description.internal.DescriptionError;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Finding;

/**
 * One error that keeps a dataset from being read.
 *
 * @param code the fixed code, a {@link DataErrorCode} or one of the description
 * @param inDescription whether the description is its cause and not a data file
 * @param file the file, relative to the snapshot
 * @param pointer the place in a description, a JSON Pointer
 * @param line the line in a text, from 1
 * @param column the column in the line, from 1
 * @param finding the error for the evidence
 */
public record DataError(
    String code,
    boolean inDescription,
    String file,
    Optional<String> pointer,
    OptionalInt line,
    OptionalInt column,
    Finding finding) {

  static DataError of(DescriptionError e) {
    return new DataError(
        e.code().name(), true, e.file(), e.pointer(), e.line(), e.column(), e.finding());
  }

  /**
   * One English sentence that says what is expected.
   *
   * @return the sentence
   */
  public String message() {
    return finding.message();
  }

  @Override
  public String toString() {
    String place = pointer.map(p -> "#" + p).orElse(line.isPresent() ? ":" + line.getAsInt() : "");
    return code + " " + file + place + " " + message();
  }
}
