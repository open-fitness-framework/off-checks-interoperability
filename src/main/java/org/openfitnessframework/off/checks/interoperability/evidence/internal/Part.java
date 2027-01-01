package org.openfitnessframework.off.checks.interoperability.evidence.internal;

import java.math.BigDecimal;

/**
 * What may be written into a message or a place: a name from the data model, a number the check
 * counted or measured, or the address of an object. There is no part for a value from the data;
 * never pass one as a name. A code is no part either; it is written as a {@link ShownCode}.
 */
public sealed interface Part {

  /** The longest text, in characters. A longer one is cut to this length and ends with "…". */
  int MAX_LENGTH = 256;

  /** The longest JSON Pointer, in characters; cut like any other text. */
  int MAX_POINTER_LENGTH = 4096;

  /** The most digits of a number, before and after the decimal point together. */
  int MAX_DIGITS = 40;

  /**
   * The name of a file, an object type or a property.
   *
   * @param name the name as in the data
   * @return the part
   */
  static Name name(String name) {
    return new Name(name);
  }

  /**
   * A number the check counted.
   *
   * @param number the number
   * @return the part
   */
  static Amount number(long number) {
    return new Amount(BigDecimal.valueOf(number));
  }

  /**
   * A number the check measured.
   *
   * @param number the number
   * @return the part
   */
  static Amount number(BigDecimal number) {
    return new Amount(number);
  }

  /**
   * The address of an object by its row number.
   *
   * @param row the row number
   * @return the part
   */
  static Address row(long row) {
    return new Row(row);
  }

  /**
   * The address of an object by the id its file format gives it, never an identifier from the
   * properties of the object.
   *
   * @param id the technical id
   * @return the part
   */
  static Address id(String id) {
    return new Id(id);
  }

  /**
   * A place in a dataset description or a model file. It may contain a code that the provider wrote
   * there as a member name, the only exception to the rule above.
   *
   * @param pointer the JSON Pointer (RFC 6901), empty for the whole document
   * @return the part
   */
  static Pointer pointer(String pointer) {
    return new Pointer(pointer);
  }

  /**
   * The text for a message.
   *
   * @return the text
   */
  String text();

  /**
   * A name.
   *
   * @param text the name, cut to {@link #MAX_LENGTH}
   */
  record Name(String text) implements Part {
    /** Cuts the name. */
    public Name {
      text = cut(text);
    }
  }

  /**
   * A number.
   *
   * @param value the value, with at most {@link #MAX_DIGITS} digits
   */
  record Amount(BigDecimal value) implements Part {
    /** Refuses a number that would fill the evidence with digits. */
    public Amount {
      if (value.precision() > MAX_DIGITS || Math.abs((long) value.scale()) > MAX_DIGITS) {
        throw new IllegalArgumentException("a number has at most " + MAX_DIGITS + " digits");
      }
    }

    @Override
    public String text() {
      return value.toPlainString();
    }
  }

  /** The address of an object. */
  sealed interface Address extends Part {}

  /**
   * An address by row number.
   *
   * @param row the row number
   */
  record Row(long row) implements Address {
    @Override
    public String text() {
      return Long.toString(row);
    }
  }

  /**
   * An address by technical id.
   *
   * @param text the id, cut to {@link #MAX_LENGTH}
   */
  record Id(String text) implements Address {
    /** Cuts the id. */
    public Id {
      text = cut(text);
    }
  }

  /**
   * A JSON Pointer.
   *
   * @param text the pointer, cut to {@link #MAX_POINTER_LENGTH}
   */
  record Pointer(String text) implements Part {
    /** Cuts the pointer. */
    public Pointer {
      text = cut(text, MAX_POINTER_LENGTH);
    }
  }

  private static String cut(String text) {
    return cut(text, MAX_LENGTH);
  }

  private static String cut(String text, int length) {
    return text.codePointCount(0, text.length()) <= length
        ? text
        : text.substring(0, text.offsetByCodePoints(0, length - 1)) + "…";
  }
}
