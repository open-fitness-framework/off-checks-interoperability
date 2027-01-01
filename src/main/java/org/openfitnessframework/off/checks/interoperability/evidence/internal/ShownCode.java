package org.openfitnessframework.off.checks.interoperability.evidence.internal;

import java.util.List;

/**
 * A code of the data in the evidence: the only value from the data that can be written. It exists
 * only for an element whose values are codes, and is short.
 */
public final class ShownCode {

  /** The longest code, in characters; a longer one is cut to this length, with "…" at the cut. */
  public static final int MAX_LENGTH = 50;

  private static final List<String> ADDRESSES = List.of("http:", "https:", "urn:");

  private final String text;

  private ShownCode(String text) {
    this.text = text;
  }

  /**
   * A code that the data uses. A long one is cut at its end, an address at its beginning, because
   * its end holds the code.
   *
   * @param element the element that has the code
   * @param code the code
   * @return the code as it is written
   * @throws IllegalArgumentException if the values of the element are no codes
   */
  public static ShownCode of(MayHoldCodes element, String code) {
    if (!element.holdsCodes()) {
      throw new IllegalArgumentException("only a code may be shown, no other value from the data");
    }
    int length = code.codePointCount(0, code.length());
    if (length <= MAX_LENGTH) {
      return new ShownCode(code);
    }
    boolean isAddress =
        ADDRESSES.stream().anyMatch(a -> code.regionMatches(true, 0, a, 0, a.length()));
    return new ShownCode(
        isAddress
            ? "…" + code.substring(code.offsetByCodePoints(0, length - MAX_LENGTH + 1))
            : code.substring(0, code.offsetByCodePoints(0, MAX_LENGTH - 1)) + "…");
  }

  /**
   * The code as it is written.
   *
   * @return at most {@link #MAX_LENGTH} characters
   */
  public String text() {
    return text;
  }
}
