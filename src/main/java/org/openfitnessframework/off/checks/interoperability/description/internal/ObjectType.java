package org.openfitnessframework.off.checks.interoperability.description.internal;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * One object type of a dataset: where it is in the data, what it means, and where the elements of
 * its model are.
 *
 * @param file the data file, relative to the snapshot
 * @param source the name of the object type or table in that file, exactly as written
 * @param title the title, from the model or, if it has none, from the description
 * @param description the explanation, from the model or, if it has none, from the description
 * @param modelFile the model file, relative to the snapshot
 * @param model the model; empty if none is named, which is a gap
 * @param locations where elements of the model are, by {@link Element#path()}
 * @param additions elements that the model does not cover; their first name is the name or path in
 *     the data, exactly as written
 */
public record ObjectType(
    String file,
    String source,
    Optional<String> title,
    Optional<String> description,
    Optional<String> modelFile,
    Optional<Model> model,
    Map<List<String>, Location> locations,
    List<Element> additions) {

  /** Copies the collections. */
  public ObjectType {
    locations = Collections.unmodifiableMap(new LinkedHashMap<>(locations));
    additions = List.copyOf(additions);
  }

  /**
   * Where an element of the model is in the data.
   *
   * @param element the element, also a nested one
   * @return its place, empty if the description does not say it
   */
  public Optional<Location> location(Element element) {
    return Optional.ofNullable(locations.get(element.path())).filter(l -> !l.from().isEmpty());
  }

  /**
   * The properties of the model without a place in the data. Nested elements are optional and never
   * listed.
   *
   * @return the missing ones, in the order of the model
   */
  public List<Element> withoutLocation() {
    return model.stream()
        .flatMap(m -> m.elements().stream())
        .filter(e -> location(e).isEmpty())
        .toList();
  }
}
