package org.openfitnessframework.off.checks.interoperability.description.internal;

import java.util.List;
import java.util.Optional;
import org.openfitnessframework.off.core.json.JsonObject;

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
 * @param content the whole file as JSON. Two models have the same content if only line ends, spaces
 *     or the order of members differ
 */
public record Model(
    String id,
    Optional<String> title,
    Optional<String> description,
    Optional<String> language,
    List<Element> elements,
    JsonObject content) {
  /** Copies the list. */
  public Model {
    elements = List.copyOf(elements);
  }

  /**
   * The properties that every object must have. A name in {@code required} that is no property of
   * the model does not count, nor does one inside a nested property.
   *
   * @return the mandatory ones, in the order of the model
   */
  public List<Element> mandatory() {
    return elements.stream().filter(Element::required).toList();
  }
}
