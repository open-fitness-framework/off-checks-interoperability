package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.util.OptionalInt;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Recognises coordinate reference systems of the EPSG register. Nothing is looked up. */
final class Epsg {

  private static final Pattern NAME =
      Pattern.compile(
          "(?:http://www\\.opengis\\.net/def/crs/EPSG/0/"
              + "|urn:ogc:def:crs:EPSG:(?:[0-9]+(?:\\.[0-9]+)*)?:)([0-9]+)");
  private static final Pattern NUMBER = Pattern.compile("[1-9][0-9]{0,8}");

  private Epsg() {}

  /** The code in an address or name, or {@link Slot#UNKNOWN_SYSTEM}. */
  static int code(String name) {
    Matcher matcher = NAME.matcher(name);
    return matcher.matches() ? number(matcher.group(1)) : Slot.UNKNOWN_SYSTEM;
  }

  /** The code as the view shows it: empty for {@link Slot#UNKNOWN_SYSTEM}. */
  static OptionalInt known(int code) {
    return code == Slot.UNKNOWN_SYSTEM ? OptionalInt.empty() : OptionalInt.of(code);
  }

  /** The code written as a number, or {@link Slot#UNKNOWN_SYSTEM}. */
  static int number(String text) {
    return NUMBER.matcher(text).matches() ? Integer.parseInt(text) : Slot.UNKNOWN_SYSTEM;
  }
}
