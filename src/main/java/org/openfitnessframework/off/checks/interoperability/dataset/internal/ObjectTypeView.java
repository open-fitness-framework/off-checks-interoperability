package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.util.List;
import org.openfitnessframework.off.checks.interoperability.description.internal.Kind;
import org.openfitnessframework.off.checks.interoperability.description.internal.ObjectType;

/**
 * A described object type with what the data has.
 *
 * @param description its description
 * @param names all forms of its name in the data, with and without prefix
 * @param objects the number of objects
 * @param elements the elements of the data: first those that the description names, in its order,
 *     then the others in the order of the data
 * @param values the values that the description defines, in its order
 */
public record ObjectTypeView(
    ObjectType description,
    List<String> names,
    long objects,
    List<ElementView> elements,
    List<ValueView> values) {
  /** Copies the lists. */
  public ObjectTypeView {
    names = List.copyOf(names);
    elements = List.copyOf(elements);
    values = List.copyOf(values);
  }

  /**
   * The identifiers that have a place in the data. The first is the main identifier: that of the
   * model, or without one the first addition with the role. The others are further identifiers.
   *
   * @return the identifiers, empty if the object type has none
   */
  public List<ValueView> identifiers() {
    // a model has at most one, and its properties come before the additions
    return values.stream().filter(v -> v.element().kind() == Kind.IDENTIFIER).toList();
  }

  /**
   * Whether the description puts a prefix before the main identifier.
   *
   * @return {@code false} without a prefix, or without an identifier
   */
  public boolean isMainIdentifierPrefixed() {
    return identifiers().stream().findFirst().map(v -> !v.prefix().isEmpty()).orElse(false);
  }

  /**
   * Whether the objects are spatial: the data or a described value has a geometry, even if it is
   * empty in every object.
   *
   * @return {@code true} with a geometry
   */
  public boolean hasGeometry() {
    return elements.stream().anyMatch(ElementView::geometry)
        || values.stream().anyMatch(v -> v.element().kind() == Kind.GEOMETRY);
  }
}
