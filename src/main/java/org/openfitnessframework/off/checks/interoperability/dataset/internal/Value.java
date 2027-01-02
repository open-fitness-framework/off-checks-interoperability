package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.openfitnessframework.off.checks.interoperability.description.internal.Element;
import org.openfitnessframework.off.checks.interoperability.description.internal.Kind;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Part;

/**
 * A value that the description defines, while objects are read: one element, several joined ones,
 * or either of them on a linked object.
 */
final class Value {

  /** The most different codes of an element. */
  static final int MAX_CODES = 10_000;

  /** The longest code that the view shows completely. */
  static final int MAX_CODE_LENGTH = 1_000;

  /** What one object has: the texts are only there if something needs them. */
  record Outcome(Presence presence, List<String> texts) {
    static final Outcome EMPTY = new Outcome(Presence.EMPTY, List.of());
    static final Outcome WITH_REASON = new Outcome(Presence.EMPTY_WITH_REASON, List.of());

    static Outcome without(boolean reason) {
      return reason ? WITH_REASON : EMPTY;
    }
  }

  /** A code in use; the fingerprint tells shortened ones apart. */
  private record Code(String shown, @Nullable Fingerprint full) {
    static Code of(String text) {
      if (text.length() <= MAX_CODE_LENGTH) {
        return new Code(text, null);
      }
      int half = MAX_CODE_LENGTH / 2;
      int head = Character.isHighSurrogate(text.charAt(half - 1)) ? half - 1 : half;
      int tail = text.length() - half;
      tail = Character.isLowSurrogate(text.charAt(tail)) ? tail + 1 : tail;
      return new Code(text.substring(0, head) + "…" + text.substring(tail), Fingerprint.of(text));
    }
  }

  private static final class Use {
    private final Part.Address first;
    private final Optional<String> target;
    private long objects;

    Use(Part.Address first, Optional<String> target) {
      this.first = first;
      this.target = target;
    }
  }

  private final Element element;
  private final boolean addition;
  private final List<Slot> parts;
  private final String separator;
  private final Optional<String> prefix;
  private final Map<String, Optional<String>> mapping;
  private final List<Value> self = List.of(this);
  private final @Nullable LinkedValues linked;
  private final Map<Code, Use> codes = new LinkedHashMap<>();
  private long withValue;
  private long withReason;
  private long ambiguous;
  private boolean keepsGaps;
  private boolean readsTargets;
  private final List<Part.Address> empty = new ArrayList<>();
  private final List<Part.Address> emptyWithReason = new ArrayList<>();
  private final List<Part.Address> emptyAmbiguous = new ArrayList<>();

  /**
   * A value.
   *
   * @param parts the elements of the data, one or several
   * @param prefix the text before every value of an identifier
   * @param mapping for codes of the data the code of the model
   * @param linked the values of the linked objects, {@code null} if it is on the object itself
   */
  Value(
      Element element,
      boolean addition,
      List<Slot> parts,
      String separator,
      Optional<String> prefix,
      Map<String, Optional<String>> mapping,
      @Nullable LinkedValues linked) {
    this.element = element;
    this.addition = addition;
    this.parts = List.copyOf(parts);
    this.separator = separator;
    this.prefix = prefix;
    this.mapping = mapping;
    this.linked = linked;
    for (Slot part : parts) {
      if (parts.size() > 1 || linked != null || needsText(element)) {
        part.keepText();
      }
      if (parts.size() == 1) {
        part.isWholeOf(this);
        if (element.kind() == Kind.GEOMETRY) {
          part.expectGeometry();
        }
      }
    }
  }

  private static boolean needsText(Element element) {
    return element.kind() == Kind.CODE
        || element.kind() == Kind.IDENTIFIER
        || !element.nullValues().isEmpty();
  }

  Element element() {
    return element;
  }

  boolean isAddition() {
    return addition;
  }

  @Nullable LinkedValues linked() {
    return linked;
  }

  /** The addresses of objects without a value are needed. */
  void keepGaps() {
    keepsGaps = true;
  }

  /** Its texts are the names that references point to, in the form in which names are compared. */
  void readTargets() {
    readsTargets = true;
    if (parts.size() == 1) {
      parts.getFirst().keepTargets();
    }
  }

  /** Its texts are needed as codes, whatever the description says about its kind. */
  void readCodes() {
    parts.forEach(Slot::keepText);
  }

  /** The codes among the texts of an object, with what the description maps them to. */
  List<LineCode> codes(Outcome outcome) {
    return outcome.texts().stream()
        .map(text -> new LineCode(text, mapping.getOrDefault(text, Optional.empty())))
        .toList();
  }

  /** The only element that holds it on the object itself, or {@code null}. */
  @Nullable Slot slot() {
    return linked == null && parts.size() == 1 ? parts.getFirst() : null;
  }

  long ambiguous() {
    return ambiguous;
  }

  private Optional<String> target(String code) {
    Optional<String> mapped = mapping.get(code);
    return mapped != null ? mapped : element.codes().flatMap(c -> c.find(code));
  }

  /** Whether a text is a value, or one that the model lists as nothing. */
  Presence presenceOf(String text) {
    if (element.nullValues().isEmpty()) {
      return Presence.WITH_VALUE;
    }
    Optional<String> nothing =
        element.nullValue(text).or(() -> target(text).flatMap(element::nullValue));
    if (nothing.isEmpty()) {
      return Presence.WITH_VALUE;
    }
    return element.codes().filter(c -> c.explains(nothing.get())).isPresent()
        ? Presence.EMPTY_WITH_REASON
        : Presence.EMPTY;
  }

  /** What the current object has in the elements of this value. */
  Outcome read() {
    if (parts.size() == 1) {
      Slot only = parts.getFirst();
      Presence presence = only.presence(self);
      if (readsTargets && presence == Presence.WITH_VALUE) {
        return new Outcome(presence, List.copyOf(only.targets()));
      }
      return presence == Presence.WITH_VALUE
          ? new Outcome(
              presence,
              only.texts().stream().filter(t -> presenceOf(t) == Presence.WITH_VALUE).toList())
          : Outcome.without(presence == Presence.EMPTY_WITH_REASON);
    }
    List<String> texts = new ArrayList<>();
    boolean isEmpty = false;
    boolean allWithReason = true;
    for (Slot part : parts) {
      if (part.texts().isEmpty()) {
        isEmpty = true;
        allWithReason &= part.rawPresence() == Presence.EMPTY_WITH_REASON;
      } else {
        texts.add(part.texts().getFirst());
      }
    }
    if (isEmpty) {
      return Outcome.without(allWithReason);
    }
    String joined = String.join(separator, texts);
    Presence presence = presenceOf(joined);
    return presence == Presence.WITH_VALUE
        ? new Outcome(presence, List.of(joined))
        : Outcome.without(presence == Presence.EMPTY_WITH_REASON);
  }

  /** The identifiers of an object as they are meant: with the prefix, without spaces around. */
  List<String> identifiers(Outcome outcome) {
    return prefix.isEmpty()
        ? outcome.texts()
        : outcome.texts().stream().map(t -> Xml.trim(prefix.get() + t)).toList();
  }

  /** Counts the current object, an object of the type that the value belongs to. */
  void count(TypeReading type, Part.Address address, @Nullable String key) throws StopReading {
    Outcome outcome;
    List<Part.Address> without = empty;
    if (linked == null) {
      outcome = read();
    } else {
      LinkedValues.Match match = linked.match(key);
      outcome = linked.outcome(match);
      if (match.isAmbiguous()) {
        ambiguous++;
        without = emptyAmbiguous;
      }
    }
    switch (outcome.presence()) {
      case WITH_VALUE -> withValue++;
      case EMPTY_WITH_REASON -> {
        withReason++;
        without = emptyWithReason;
      }
      case EMPTY -> {}
    }
    if (keepsGaps && outcome.presence() != Presence.WITH_VALUE) {
      without.add(address);
    }
    if (element.kind() == Kind.CODE) {
      for (String text : outcome.texts()) {
        Code code = Code.of(text);
        Use use = codes.get(code);
        if (use == null) {
          if (codes.size() == MAX_CODES) {
            throw new StopReading(DataRule.LIMIT_CODES, type.source(), name());
          }
          use = new Use(address, target(text));
          codes.put(code, use);
        }
        use.objects++;
      }
    }
  }

  /** What the data calls it: all forms of the names of its elements. */
  List<String> names() {
    return parts.stream().flatMap(p -> p.names().stream()).distinct().toList();
  }

  /** The name in the description: of the property in the model, or of the addition. */
  String name() {
    return String.join("/", element.path());
  }

  ValueView view(long objects) {
    return new ValueView(
        element,
        addition,
        linked == null && parts.size() == 1
            ? Optional.of(parts.getFirst().path())
            : Optional.empty(),
        prefix,
        parts.size() == 1 && linked == null && prefix.isEmpty() && parts.getFirst().isRowNumber(),
        new Counts(withValue, withReason, objects - withValue - withReason),
        codes.entrySet().stream()
            .map(e ->
                new CodeCount(
                    e.getKey().shown(),
                    e.getValue().objects,
                    e.getValue().first,
                    e.getValue().target))
            .toList(),
        keepsGaps ? new Gaps(empty, emptyWithReason, emptyAmbiguous) : Gaps.UNKNOWN,
        linked == null ? Optional.empty() : linked.lost());
  }
}
