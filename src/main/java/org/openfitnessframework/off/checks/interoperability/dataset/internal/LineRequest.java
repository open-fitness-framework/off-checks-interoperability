package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.util.List;

/**
 * Which lines a check wants, in the terms of a model: no names of the data.
 *
 * @param model the address of the model whose objects are lines
 * @param geometry the path of its property with the line
 * @param references the paths of its properties that name what the line connects
 */
public record LineRequest(String model, List<String> geometry, List<List<String>> references) {
  /** Copies the lists. */
  public LineRequest {
    geometry = List.copyOf(geometry);
    references = references.stream().map(List::copyOf).toList();
  }
}
