package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.Value.Outcome;

/**
 * The values of one property that are on linked objects, by the number of the object they belong
 * to. Texts are kept only for codes, each once; otherwise a fingerprint is enough to compare them.
 */
final class LinkedValues {

  private static final byte NOTHING = 0;
  private static final byte EMPTY = 1;
  private static final byte WITH_REASON = 2;
  private static final byte VALUE = 3;
  private static final byte AMBIGUOUS = 4;

  private final Links links;
  private final boolean reachable;
  private final boolean keepsTexts;
  private byte[] states = new byte[64];
  private long[] prints = new long[64];
  private int[] textNumbers = new int[64];
  private final List<List<String>> texts = new ArrayList<>();
  private final Map<List<String>, Integer> known = new HashMap<>();
  private long uncomparable;

  /**
   * Linked values.
   *
   * @param owner the type of the objects that the values belong to
   * @param links the links of the objects that hold them
   * @param keepsTexts whether the texts are needed
   */
  LinkedValues(TypeReading owner, Links links, boolean keepsTexts) {
    this.links = links;
    this.reachable = links.holder().canLinkTo(owner);
    this.keepsTexts = keepsTexts;
  }

  Links links() {
    return links;
  }

  /** One more linked object for an object. */
  void add(int number, Outcome outcome) {
    if (number >= states.length) {
      int size = Math.max(number + 1, states.length * 2);
      states = Arrays.copyOf(states, size);
      prints = Arrays.copyOf(prints, size);
      textNumbers = Arrays.copyOf(textNumbers, size);
    }
    byte state = states[number];
    switch (outcome.presence()) {
      case WITH_VALUE -> {
        // a value without a text, such as an image, is never the same as another one
        long print =
            outcome.texts().isEmpty() ? ++uncomparable : Fingerprint.of(outcome.texts()).high();
        if (state == VALUE || state == AMBIGUOUS) {
          states[number] = state == VALUE && prints[number] == print ? VALUE : AMBIGUOUS;
          return;
        }
        states[number] = VALUE;
        prints[number] = print;
        if (keepsTexts) {
          textNumbers[number] =
              known.computeIfAbsent(
                  outcome.texts(),
                  t -> {
                    texts.add(t);
                    return texts.size() - 1;
                  });
        }
      }
      case EMPTY_WITH_REASON -> states[number] = state == NOTHING ? WITH_REASON : state;
      case EMPTY -> states[number] = state == NOTHING || state == WITH_REASON ? EMPTY : state;
    }
  }

  private byte state(int number) {
    return number < 0 || number >= states.length ? NOTHING : states[number];
  }

  /** The number of an object of the owner, or -1 if nothing points to it. */
  private int find(@Nullable String key) {
    return reachable ? links.find(key) : -1;
  }

  boolean isAmbiguous(@Nullable String key) {
    return state(find(key)) == AMBIGUOUS;
  }

  /** What an object has through its links. */
  Outcome of(@Nullable String key) {
    int number = find(key);
    return switch (state(number)) {
      case VALUE ->
          new Outcome(Presence.WITH_VALUE, keepsTexts ? texts.get(textNumbers[number]) : List.of());
      case WITH_REASON -> Outcome.WITH_REASON;
      default -> Outcome.EMPTY;
    };
  }
}
