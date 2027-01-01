package org.openfitnessframework.off.checks.interoperability.description.internal;

import java.util.List;
import java.util.Optional;

/**
 * A property of a model or an addition, in the terms of OGC Schemas. An empty value is not filled
 * in.
 *
 * @param path the names from the object type to this element; more than one for a nested element.
 *     Parts of a list are named without a position
 * @param kind the kind, derived from the other members
 * @param title the title
 * @param description the explanation
 * @param type the type of JSON Schema, empty for a geometry
 * @param format the {@code format}
 * @param required whether the object that contains it must have it
 * @param role the {@code x-ogc-role}
 * @param unit the {@code x-ogc-unit}
 * @param unitLanguage the {@code x-ogc-unitLang}
 * @param definition the address of its definition, never opened
 * @param codes its codes, if it has a code list
 * @param nullValues the values that stand for nothing
 * @param collectionId the {@code x-ogc-collectionId}
 * @param parts the nested elements
 */
public record Element(
    List<String> path,
    Kind kind,
    Optional<String> title,
    Optional<String> description,
    Optional<String> type,
    Optional<String> format,
    boolean required,
    Optional<String> role,
    Optional<String> unit,
    Optional<String> unitLanguage,
    Optional<String> definition,
    Optional<CodeList> codes,
    List<String> nullValues,
    Optional<String> collectionId,
    List<Element> parts) {

  /** Copies the lists. */
  public Element {
    path = List.copyOf(path);
    nullValues = List.copyOf(nullValues);
    parts = List.copyOf(parts);
  }

  /**
   * The name of the element in the object that contains it.
   *
   * @return the last name of the path
   */
  public String name() {
    return path.getLast();
  }

  /**
   * The path of the property that contains this element.
   *
   * @return the path, empty for an element of the object type itself
   */
  public List<String> container() {
    return path.subList(0, path.size() - 1);
  }
}
