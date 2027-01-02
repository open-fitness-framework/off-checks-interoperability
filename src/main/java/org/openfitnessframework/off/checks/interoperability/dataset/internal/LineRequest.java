package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.util.List;
import java.util.Optional;

/**
 * Which lines a check wants, in the terms of a model: no names of the data.
 *
 * @param model the address of the model whose objects are lines
 * @param geometry the path of its property with the line
 * @param references the paths of its properties that name what the line connects
 * @param code the path of a property with a code, if the check needs one
 */
public record LineRequest(
    String model,
    List<String> geometry,
    List<List<String>> references,
    Optional<List<String>> code) {
  /** Copies the lists. */
  public LineRequest {
    geometry = List.copyOf(geometry);
    references = references.stream().map(List::copyOf).toList();
    code = code.map(List::copyOf);
  }

  /**
   * Whether a property is the one with the code.
   *
   * @param path its path in the model
   * @return {@code false} if no code is needed
   */
  boolean isCode(List<String> path) {
    return code.filter(path::equals).isPresent();
  }
}
