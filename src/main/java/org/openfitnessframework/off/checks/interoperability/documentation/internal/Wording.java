package org.openfitnessframework.off.checks.interoperability.documentation.internal;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Whether a title or a description says more than a name. */
enum Wording {
  /** There is no text with a letter or digit. */
  NOTHING,
  /** The texts only repeat a name, or the description the title. */
  REPEATS,
  /** At least one of them says more. */
  EXPLAINS;

  /**
   * Compares the texts without case, spaces and all characters but letters and digits.
   *
   * @param names what the thing is called
   */
  static Wording of(Optional<String> title, Optional<String> description, List<String> names) {
    String shortText = title.map(Wording::plain).orElse("");
    String longText = description.map(Wording::plain).orElse("");
    if (shortText.isEmpty() && longText.isEmpty()) {
      return NOTHING;
    }
    List<String> known = names.stream().map(Wording::plain).toList();
    boolean titleExplains = !shortText.isEmpty() && !known.contains(shortText);
    boolean descriptionExplains =
        !longText.isEmpty() && !known.contains(longText) && !longText.equals(shortText);
    return titleExplains || descriptionExplains ? EXPLAINS : REPEATS;
  }

  private static String plain(String text) {
    StringBuilder plain = new StringBuilder();
    Normalizer.normalize(text, Normalizer.Form.NFC)
        .codePoints()
        .filter(Character::isLetterOrDigit)
        .forEach(plain::appendCodePoint);
    // in both directions, because some letters have only one of the cases
    return plain.toString().toUpperCase(Locale.ROOT).toLowerCase(Locale.ROOT);
  }
}
