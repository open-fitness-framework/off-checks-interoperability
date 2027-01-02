package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.io.IOException;
import org.jspecify.annotations.Nullable;

/** Stops reading a data file, also through the XML parser. It holds no value from the data. */
final class StopReading extends IOException {

  private static final long serialVersionUID = 1L;

  private final DataRule rule;
  private final int line;
  private final int column;
  private final @Nullable String type;
  private final @Nullable String element;
  private final @Nullable Long row;

  /** A problem of one object: by its position in the text of the file, or by its row number. */
  StopReading(
      DataRule rule,
      int line,
      int column,
      @Nullable String type,
      @Nullable String element,
      @Nullable Long row) {
    super(rule.name());
    this.rule = rule;
    this.line = line;
    this.column = column;
    this.type = type;
    this.element = element;
    this.row = row;
  }

  /** A problem at a position in the text of the file; line 0 for the file as a whole. */
  StopReading(DataRule rule, int line, int column) {
    this(rule, line, column, null, null, null);
  }

  /** A problem of an object type or of one of its elements. */
  StopReading(DataRule rule, String type, @Nullable String element) {
    this(rule, 0, 0, type, element, null);
  }

  DataRule rule() {
    return rule;
  }

  int line() {
    return line;
  }

  int column() {
    return column;
  }

  @Nullable String type() {
    return type;
  }

  @Nullable String element() {
    return element;
  }

  @Nullable Long row() {
    return row;
  }
}
