package org.openfitnessframework.off.checks.interoperability.description.internal;

import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import org.jspecify.annotations.Nullable;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Finding;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Part;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Place;
import org.openfitnessframework.off.core.SourcePosition;

/** One mistake in a dataset description or a model file. Immutable. */
public final class DescriptionError {

  private final Rule rule;
  private final String file;
  private final @Nullable String pointer;
  private final @Nullable SourcePosition position;
  private final Finding finding;

  /** An error has a pointer, or, if the text cannot be read as JSON, a position. */
  DescriptionError(
      Rule rule,
      String file,
      @Nullable String pointer,
      @Nullable SourcePosition position,
      List<Part> parts) {
    this.rule = rule;
    this.file = file;
    this.pointer = pointer;
    this.position = position;
    Place place = Place.file(file);
    if (pointer != null) {
      place = place.pointer(pointer);
    } else if (position != null) {
      place = place.position(position.line(), position.column());
    }
    this.finding = Finding.of(rule, place, parts.toArray(Part[]::new));
  }

  /**
   * The fixed code.
   *
   * @return the code
   */
  public ErrorCode code() {
    return rule.errorCode();
  }

  /**
   * The file, relative to the snapshot with {@code /}. If the description is missing, the file that
   * is expected.
   *
   * @return the path
   */
  public String file() {
    return file;
  }

  /**
   * The place as a JSON Pointer (RFC 6901), {@code ""} for the whole file.
   *
   * @return the pointer, empty if the text cannot be read as JSON
   */
  public Optional<String> pointer() {
    return Optional.ofNullable(pointer);
  }

  /**
   * The line in the file, from 1.
   *
   * @return the line, only without a pointer
   */
  public OptionalInt line() {
    return position == null ? OptionalInt.empty() : OptionalInt.of(position.line());
  }

  /**
   * The column in the line, from 1, in characters.
   *
   * @return the column, only without a pointer
   */
  public OptionalInt column() {
    return position == null ? OptionalInt.empty() : OptionalInt.of(position.column());
  }

  /**
   * One English sentence that says what is expected.
   *
   * @return the sentence
   */
  public String message() {
    return finding.message();
  }

  /**
   * The error for the evidence.
   *
   * @return the finding
   */
  public Finding finding() {
    return finding;
  }

  @Override
  public String toString() {
    String place = position == null ? "#" + pointer : ":" + position.line();
    return code() + " " + file + place + " " + message();
  }
}
