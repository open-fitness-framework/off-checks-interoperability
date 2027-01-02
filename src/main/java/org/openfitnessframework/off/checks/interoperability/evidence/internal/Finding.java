package org.openfitnessframework.off.checks.interoperability.evidence.internal;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * One gap or hint: its kind, its place, the parts of its message, its measured numbers, for a code
 * in use the code, and for a gap between datasets its sides. Immutable.
 */
public final class Finding {

  private static final Pattern CODE = Pattern.compile("[A-Z][A-Z0-9]*(_[A-Z0-9]+)*");
  private static final Pattern PLACE_FOR = Pattern.compile("\\{([a-z]+)}");

  private final FindingKind kind;
  private final Place place;
  private final List<Part> parts;
  private final List<Part.Amount> measured;
  private final @Nullable ShownCode codeInUse;
  private final List<Side> sides;

  private Finding(
      FindingKind kind,
      Place place,
      List<Part> parts,
      List<Part.Amount> measured,
      @Nullable ShownCode codeInUse,
      List<Side> sides) {
    this.kind = kind;
    this.place = place;
    this.parts = parts;
    this.measured = measured;
    this.codeInUse = codeInUse;
    this.sides = sides;
  }

  /**
   * A finding of a kind from the fixed list of a check.
   *
   * @param kind a constant of the check's enum
   * @param place where it is
   * @param parts what fills the places of the message, in order
   * @param <K> the enum
   * @return the finding
   */
  public static <K extends Enum<K> & FindingKind> Finding of(K kind, Place place, Part... parts) {
    return new Finding(kind, place, List.of(parts), List.of(), null, List.of());
  }

  /**
   * The same finding with its measured numbers.
   *
   * @param numbers one number for each of the kind's quantities, in their order
   * @return the new finding
   */
  public Finding measured(BigDecimal... numbers) {
    return new Finding(
        kind,
        place,
        parts,
        java.util.Arrays.stream(numbers).map(Part::number).toList(),
        codeInUse,
        sides);
  }

  /**
   * The same finding with the code of the data that it is about.
   *
   * @param code the code
   * @return the new finding
   */
  public Finding codeInUse(ShownCode code) {
    return new Finding(kind, place, parts, measured, code, sides);
  }

  /**
   * The same finding with the datasets that it lies between.
   *
   * @param between the sides, in the order of their folders
   * @return the new finding
   */
  public Finding sides(List<Side> between) {
    return new Finding(kind, place, parts, measured, codeInUse, List.copyOf(between));
  }

  /**
   * The code of the kind.
   *
   * @return the code
   * @throws IllegalArgumentException if it is not in {@code UPPER_SNAKE_CASE}
   */
  public String code() {
    String code = kind.code();
    if (!CODE.matcher(code).matches()) {
      throw new IllegalArgumentException("the code of a finding is UPPER_SNAKE_CASE");
    }
    return code;
  }

  /**
   * The message with its places filled.
   *
   * @return the English sentence
   * @throws IllegalArgumentException if the parts do not fit the places
   */
  public String message() {
    StringBuilder text = new StringBuilder();
    Matcher matcher = PLACE_FOR.matcher(kind.message());
    int used = 0;
    while (matcher.find()) {
      String wanted = matcher.group(1);
      if (used == parts.size() || !wanted.equals(typeOf(parts.get(used)))) {
        throw new IllegalArgumentException(
            kind.name() + ": part " + (used + 1) + " of the message must be a " + wanted);
      }
      matcher.appendReplacement(text, Matcher.quoteReplacement(parts.get(used++).text()));
    }
    if (used != parts.size()) {
      throw new IllegalArgumentException(kind.name() + ": the message has no place for every part");
    }
    return matcher.appendTail(text).toString();
  }

  private static String typeOf(Part part) {
    return switch (part) {
      case Part.Name n -> "name";
      case Part.Amount n -> "number";
      case Part.Address a -> "address";
      case Part.Pointer p -> "pointer";
    };
  }

  /** What is listed for this finding: its place, its code and its measured numbers. */
  Occurrence occurrence() {
    if (measured.size() != kind.quantities().size()) {
      throw new IllegalArgumentException(
          kind.name() + ": needs " + kind.quantities().size() + " measured numbers");
    }
    return new Occurrence(place, codeInUse, sides, kind.quantities(), measured);
  }

  /**
   * One listed occurrence.
   *
   * @param place where it is
   * @param codeInUse the code of the data that it is about
   * @param sides the datasets that it lies between
   * @param quantities what was measured
   * @param measured the numbers, one per quantity
   */
  record Occurrence(
      Place place,
      @Nullable ShownCode codeInUse,
      List<Side> sides,
      List<FindingKind.Quantity> quantities,
      List<Part.Amount> measured) {

    void write(JsonOut out) throws IOException {
      out.beginObject();
      out.name("place");
      place.write(out);
      if (codeInUse != null) {
        out.member("codeInUse", codeInUse.text());
      }
      if (!sides.isEmpty()) {
        out.name("sides").beginArray();
        for (Side side : sides) {
          side.write(out);
        }
        out.endArray();
      }
      if (!quantities.isEmpty()) {
        out.name("measured").beginArray();
        for (int i = 0; i < quantities.size(); i++) {
          out.beginObject().member("name", quantities.get(i).name());
          out.name("value").value(measured.get(i).value());
          out.member("unit", quantities.get(i).unit()).endObject();
        }
        out.endArray();
      }
      out.endObject();
    }
  }
}
