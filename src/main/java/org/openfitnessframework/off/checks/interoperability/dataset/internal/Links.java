package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * The links of one object type through one element: every object that something points to has a
 * number.
 */
final class Links {

  /** The most objects that are pointed to. */
  static final int MAX = 1_000_000;

  private final TypeReading holder;
  private final Slot via;
  private final Map<Fingerprint, Integer> numbers = new HashMap<>();
  private final List<Value> values = new ArrayList<>();

  /**
   * Links.
   *
   * @param holder the type of the objects that point to others
   * @param via their element that does so
   */
  Links(TypeReading holder, Slot via) {
    this.holder = holder;
    this.via = via;
    via.keepLinks();
  }

  TypeReading holder() {
    return holder;
  }

  boolean isThrough(TypeReading type, Slot element) {
    return holder.equals(type) && via.equals(element);
  }

  void add(Value value) {
    values.add(value);
  }

  /** The keys of the objects that the current one points to. */
  List<String> keys() {
    return via.links();
  }

  /** The number of an object that something points to, or -1. */
  int find(@Nullable String key) {
    return key == null ? -1 : numbers.getOrDefault(Fingerprint.of(key), -1);
  }

  /** Takes over what the current object holds for the objects it points to. */
  void read() throws StopReading {
    if (via.links().isEmpty()) {
      return;
    }
    List<Value.Outcome> outcomes = values.stream().map(Value::read).toList();
    for (String key : via.links()) {
      Fingerprint print = Fingerprint.of(key);
      Integer number = numbers.get(print);
      if (number == null) {
        number = numbers.size();
        if (number == MAX) {
          throw new StopReading(DataRule.LIMIT_LINKS, holder.source(), null);
        }
        numbers.put(print, number);
      }
      for (int i = 0; i < outcomes.size(); i++) {
        LinkedValues linked = values.get(i).linked();
        if (linked != null) {
          linked.add(number, outcomes.get(i));
        }
      }
    }
  }
}
