package org.openfitnessframework.off.checks.interoperability.description.internal;

import java.util.List;
import java.util.Optional;

/**
 * The model of one object type, from a file in OGC Schemas. It does not depend on the format of the
 * data or on the place of the file.
 *
 * @param id the address of the model, never opened
 * @param title the title of the object type
 * @param description the explanation of the object type
 * @param language the language of the explanations, if the model states it with {@code
 *     x-off-language}
 * @param elements its properties, in the order of the file
 */
public record Model(
    String id,
    Optional<String> title,
    Optional<String> description,
    Optional<String> language,
    List<Element> elements) {
  /** Copies the list. */
  public Model {
    elements = List.copyOf(elements);
  }
}
