package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Part;

/**
 * The links of one object type through one or several elements: every object that something points
 * to has a number.
 */
final class Links {

  /** The most objects that are pointed to. */
  static final int MAX = 1_000_000;

  private final TypeReading holder;
  private final List<Slot> via;
  private final Map<Fingerprint, Integer> numbers = new HashMap<>();
  private final List<Value> values = new ArrayList<>();

  // by number: how many objects point there, and the first of them
  private int[] references = new int[64];
  private final List<Part.Address> first = new ArrayList<>();

  // references that name nothing
  private long empty;
  private int numbersBeforeEmpty;
  private Part.@Nullable Address firstEmpty;

  /**
   * Links.
   *
   * @param holder the type of the objects that point to others
   * @param via their elements that do so
   */
  Links(TypeReading holder, List<Slot> via) {
    this.holder = holder;
    this.via = via;
    via.forEach(Slot::keepLinks);
  }

  TypeReading holder() {
    return holder;
  }

  boolean isThrough(TypeReading type, List<Slot> elements) {
    return holder.equals(type) && via.equals(elements);
  }

  void add(Value value) {
    values.add(value);
  }

  /** The keys of the objects that the current one points to, each once. */
  Set<String> keys() {
    Set<String> keys = new LinkedHashSet<>();
    via.forEach(slot -> keys.addAll(slot.links()));
    keys.remove("");
    return keys;
  }

  /** The number of an object that something points to, or -1. */
  int find(String key) {
    return numbers.getOrDefault(Fingerprint.of(key), -1);
  }

  /** Takes over what the current object holds for the objects it points to. */
  void read(Part.Address address) throws StopReading {
    for (Slot slot : via) {
      for (String link : slot.links()) {
        if (link.isEmpty()) {
          if (firstEmpty == null) {
            firstEmpty = address;
            numbersBeforeEmpty = numbers.size();
          }
          empty++;
        }
      }
    }
    Set<String> keys = keys();
    if (keys.isEmpty()) {
      return;
    }
    List<Value.Outcome> outcomes = values.stream().map(Value::read).toList();
    for (String key : keys) {
      int number = number(key, address);
      references[number]++;
      for (int i = 0; i < outcomes.size(); i++) {
        LinkedValues linked = values.get(i).linked();
        if (linked != null) {
          linked.add(number, outcomes.get(i));
        }
      }
    }
  }

  private int number(String key, Part.Address address) throws StopReading {
    Fingerprint print = Fingerprint.of(key);
    Integer known = numbers.get(print);
    if (known != null) {
      return known;
    }
    int number = numbers.size();
    if (number == MAX) {
      throw new StopReading(DataRule.LIMIT_LINKS, holder.source(), null);
    }
    numbers.put(print, number);
    first.add(address);
    if (number == references.length) {
      references = Arrays.copyOf(references, number * 2);
    }
    return number;
  }

  /**
   * The references that name none of some objects.
   *
   * @param found the numbers of these objects
   */
  Optional<LostReferences> lost(BitSet found) {
    long number = empty;
    int firstLost = found.nextClearBit(0);
    for (int i = firstLost; i < first.size(); i = found.nextClearBit(i + 1)) {
      number += references[i];
    }
    if (number == 0) {
      return Optional.empty();
    }
    // numbers are given in the order of the data
    boolean isEmptyFirst =
        firstEmpty != null && (firstLost >= first.size() || firstLost >= numbersBeforeEmpty);
    Part.Address address = isEmptyFirst && firstEmpty != null ? firstEmpty : first.get(firstLost);
    return Optional.of(new LostReferences(holder.source(), number, address));
  }
}
