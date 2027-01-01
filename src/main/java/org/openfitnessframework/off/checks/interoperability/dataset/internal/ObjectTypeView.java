package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.util.List;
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
}
