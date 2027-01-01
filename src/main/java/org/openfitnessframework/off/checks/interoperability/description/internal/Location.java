package org.openfitnessframework.off.checks.interoperability.description.internal;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Where an element of the model is in the data.
 *
 * @param from its name or path, or the names of its two to five parts, exactly as written; empty if
 *     not filled in
 * @param separator the text between the parts, only needed for more than one
 * @param prefix the text before every value of an identifier
 * @param linked the object type that holds the value, if it is not this one
 * @param codes for codes of the data the code of the model they stand for; empty for a code without
 *     target. A code of the data that is not listed here has no entry
 */
public record Location(
    List<String> from,
    Optional<String> separator,
    Optional<String> prefix,
    Optional<Linked> linked,
    Map<String, Optional<String>> codes) {

  /** Copies the collections. */
  public Location {
    from = List.copyOf(from);
    codes = Collections.unmodifiableMap(new LinkedHashMap<>(codes));
  }

  /**
   * The object type that holds a linked value.
   *
   * @param file its data file, relative to the snapshot
   * @param source its name in that file
   * @param via its one to five properties that point to the object the value belongs to
   * @param to the property of that object that they name; empty for its technical key
   */
  public record Linked(String file, String source, List<String> via, Optional<String> to) {
    /** Copies the list. */
    public Linked {
      via = List.copyOf(via);
    }
  }

  /**
   * The codes of the data that are listed without a code of the model.
   *
   * @return the codes, in the order of the description
   */
  public List<String> codesWithoutTarget() {
    return codes.entrySet().stream()
        .filter(e -> e.getValue().isEmpty())
        .map(Map.Entry::getKey)
        .toList();
  }
}
