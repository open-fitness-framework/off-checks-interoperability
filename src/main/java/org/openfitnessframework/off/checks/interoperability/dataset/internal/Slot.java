package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeMap;
import org.jspecify.annotations.Nullable;
import org.openfitnessframework.off.checks.interoperability.description.internal.Kind;

/**
 * An element of the data while objects are read. The reader of a format fills in what the current
 * object has here; the counters are the same for all formats.
 */
abstract class Slot {

  /** Stands for a reference system that is not recognised. Sorts after all codes. */
  static final int UNKNOWN_SYSTEM = Integer.MAX_VALUE;

  // what the description needs from it
  private final List<Value> explanations = new ArrayList<>();
  private final List<Value> nullRules = new ArrayList<>();
  private boolean keepsText;
  private boolean keepsLinks;
  private boolean keepsKeys;
  private boolean keepsTargets;
  private boolean geometryExpected;
  private boolean countsValues;
  private boolean rowNumber;

  // what the current object has
  private boolean value;
  private boolean reason;
  private final List<String> texts = new ArrayList<>();
  private final List<String> links = new ArrayList<>();
  private final List<String> keys = new ArrayList<>();
  private final List<String> targets = new ArrayList<>();
  private final Set<GeometryType> geometries = EnumSet.noneOf(GeometryType.class);
  private final Set<Fingerprint> current = new HashSet<>();
  private final Map<Set<Integer>, Integer> systems = new LinkedHashMap<>();
  private final List<LocatedGeometry> located = new ArrayList<>();

  // all objects so far
  private boolean found;
  private long withValue;
  private long withReason;
  private final Map<GeometryType, Long> byGeometry = new EnumMap<>(GeometryType.class);
  private final Map<Integer, Long> bySystem = new TreeMap<>();
  private final Set<Fingerprint> different = new HashSet<>();

  /** The name in the data, with its path. */
  abstract String path();

  /** All forms of the name: with its path, alone, and without its prefix. */
  abstract List<String> names();

  void explain(Value value) {
    if (!explanations.contains(value)) {
      explanations.add(value);
    }
  }

  /** The element holds a value; for a text it matters how many different ones there are. */
  void countValuesOf(Value value) {
    countsValues |= value.element().kind() == Kind.TEXT;
  }

  /** The element is the whole of a value that the description defines. */
  void isWholeOf(Value whole) {
    if (!whole.element().nullValues().isEmpty()) {
      nullRules.add(whole);
    }
  }

  void keepText() {
    keepsText = true;
  }

  boolean keepsText() {
    return keepsText;
  }

  void keepLinks() {
    keepsLinks = true;
  }

  boolean keepsLinks() {
    return keepsLinks;
  }

  /** References name objects by what they have here. */
  void keepKeys() {
    keepsKeys = true;
  }

  boolean keepsKeys() {
    return keepsKeys;
  }

  /**
   * The names that references have here are needed, whether their objects are in the data or not.
   */
  void keepTargets() {
    keepsTargets = true;
  }

  boolean keepsTargets() {
    return keepsTargets;
  }

  /** Whether a text that is too long stops reading, because it cannot be left out. */
  boolean needsWholeText() {
    return keepsText || keepsLinks || keepsKeys || keepsTargets;
  }

  /** Whether a text is needed, if only to compare it. */
  boolean readsText() {
    return needsWholeText() || countsValues;
  }

  /** From now on it is only known that there are many different values. */
  void stopCounting() {
    countsValues = false;
  }

  /** The element is made for geometries, whether or not an object has one. */
  void expectGeometry() {
    geometryExpected = true;
  }

  boolean geometryExpected() {
    return geometryExpected;
  }

  /** The element is the number that the format itself gives a row. */
  void markRowNumber() {
    rowNumber = true;
  }

  boolean isRowNumber() {
    return rowNumber;
  }

  /** Forgets the last object. */
  void clear() {
    value = false;
    reason = false;
    texts.clear();
    links.clear();
    keys.clear();
    targets.clear();
    geometries.clear();
    systems.clear();
    located.clear();
    current.clear();
  }

  void markFound() {
    found = true;
  }

  boolean isFound() {
    return found;
  }

  void markValue() {
    value = true;
  }

  void markReason() {
    reason = true;
  }

  /** Takes note of a value without keeping it. */
  void compare(String text) {
    if (countsValues
        && nullRules.stream().allMatch(r -> r.presenceOf(text) == Presence.WITH_VALUE)) {
      current.add(Fingerprint.of(text));
    }
  }

  private void countDifferent() {
    different.addAll(current);
    // a value that is no text, such as an image, cannot be compared
    if (current.isEmpty() || different.size() > ElementView.MAX_DIFFERENT_VALUES) {
      stopCounting();
    }
  }

  void addText(String text) {
    if (!texts.contains(text)) {
      texts.add(text);
    }
  }

  /** A reference, by the key of the object it names; empty if it names nothing. */
  void addLink(String key) {
    links.add(key);
  }

  void addKey(String key) {
    keys.add(key);
  }

  void addTarget(String name) {
    if (!name.isEmpty()) {
      targets.add(name);
    }
  }

  void addGeometry(GeometryType type, Set<Integer> inSystems) {
    geometries.add(type);
    systems.merge(inSystems, 1, Integer::sum);
  }

  /**
   * The reference systems of the geometries that the object has here, each with the number of
   * geometries; several systems together are those of the parts of one geometry.
   */
  Map<Set<Integer>, Integer> systems() {
    return systems;
  }

  /** A geometry of {@link #addGeometry} with its positions, if they are read. */
  void addLocated(LocatedGeometry geometry) {
    located.add(geometry);
  }

  /** The geometries that the object has here, in the order of the data. */
  List<LocatedGeometry> located() {
    return located;
  }

  List<String> texts() {
    return texts;
  }

  List<String> links() {
    return links;
  }

  List<String> keys() {
    return keys;
  }

  List<String> targets() {
    return targets;
  }

  /** What the object has here, without any rule of the model. */
  Presence rawPresence() {
    return value ? Presence.WITH_VALUE : withoutValue();
  }

  private Presence withoutValue() {
    return reason ? Presence.EMPTY_WITH_REASON : Presence.EMPTY;
  }

  /** What the object has here if the values that a model lists as nothing are empty. */
  Presence presence(List<Value> rules) {
    if (!value || rules.isEmpty() || texts.isEmpty()) {
      return rawPresence();
    }
    Presence result = withoutValue();
    for (String text : texts) {
      Presence one = Presence.WITH_VALUE;
      for (Value rule : rules) {
        one = weaker(one, rule.presenceOf(text));
      }
      if (one == Presence.WITH_VALUE) {
        return one;
      }
      if (one == Presence.EMPTY_WITH_REASON) {
        result = one;
      }
    }
    return result;
  }

  private static Presence weaker(Presence a, Presence b) {
    if (a == Presence.WITH_VALUE) {
      return b;
    }
    return b == Presence.EMPTY_WITH_REASON ? b : a;
  }

  /** Counts the current object. */
  void count() {
    switch (presence(nullRules)) {
      case WITH_VALUE -> {
        withValue++;
        if (countsValues) {
          countDifferent();
        }
      }
      case EMPTY_WITH_REASON -> withReason++;
      case EMPTY -> {}
    }
    geometries.forEach(type -> byGeometry.merge(type, 1L, Long::sum));
    systems.keySet().stream()
        .flatMap(Set::stream)
        .distinct()
        .forEach(system -> bySystem.merge(system, 1L, Long::sum));
  }

  long withValue() {
    return withValue;
  }

  ElementView view(
      @Nullable String container, long objects, List<String> nested, List<UnnamedPart> unnamed) {
    return new ElementView(
        path(),
        Optional.ofNullable(container),
        found,
        explanations.stream().map(v -> new Explanation(v.element(), v.names())).distinct().toList(),
        new Counts(withValue, withReason, objects - withValue - withReason),
        geometryExpected || !byGeometry.isEmpty(),
        byGeometry,
        bySystem.entrySet().stream()
            .map(e -> new SystemCount(Epsg.known(e.getKey()), e.getValue()))
            .toList(),
        nested,
        unnamed,
        countsValues ? OptionalInt.of(different.size()) : OptionalInt.empty());
  }
}
