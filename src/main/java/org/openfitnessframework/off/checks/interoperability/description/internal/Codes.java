package org.openfitnessframework.off.checks.interoperability.description.internal;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.Set;
import org.openfitnessframework.off.core.json.JsonNumber;

/** How codes are compared. */
final class Codes {

  private Codes() {}

  /**
   * One form for all ways to write the same number, so that {@code 1} and {@code 1.0} are equal.
   */
  static String number(JsonNumber number) {
    try {
      BigDecimal value = number.bigDecimalValue().stripTrailingZeros();
      // a large exponent would fill the memory with digits
      return Math.abs((long) value.scale()) <= 1000 ? value.toPlainString() : value.toString();
    } catch (NumberFormatException e) {
      return number.text();
    }
  }

  /** The same for a number that is written as a text; any other text stays as it is. */
  static String numberInText(String text) {
    try {
      return number(new JsonNumber(text));
    } catch (IllegalArgumentException e) {
      return text;
    }
  }

  /**
   * The code of the model that a value of the description means: the code itself, or an entry of
   * the vocabulary by its full address or by the part after the address.
   *
   * @param listed the codes the model lists, empty if it only refers to them
   * @return the code, or empty if the model does not list it
   */
  static Optional<String> resolve(String value, Set<String> listed, Optional<String> vocabulary) {
    String base = vocabulary.map(v -> v.endsWith("/") ? v : v + "/").orElse("");
    if (listed.contains(value)) {
      return Optional.of(value);
    }
    if (base.isEmpty()) {
      return Optional.empty();
    }
    boolean isFull = value.startsWith(base);
    String other = isFull ? value.substring(base.length()) : base + value;
    if (listed.contains(other)) {
      return Optional.of(other);
    }
    if (!listed.isEmpty()) {
      return Optional.empty();
    }
    return Optional.of(isFull || Addresses.isAddress(value) ? value : other);
  }
}
