package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * An element of the data: a column, a direct property in GML, or a nested element that the
 * description names.
 *
 * @param name its name as in the data; a path for a nested element
 * @param container the name of the element that contains it, empty for a column or direct property
 * @param found whether it occurs in the data; {@code false} only for a path of the description that
 *     no GML object has
 * @param explanations what the description uses it for: the properties of a model and additions
 *     whose value it is, or is a part of, or that it links or contains. Empty if it is not
 *     described
 * @param counts how many objects have a value
 * @param geometry whether it holds geometries, also if all of them are empty
 * @param geometries for each type of geometry the number of objects
 * @param systems the reference systems of the geometries, by code; not recognised ones come last
 * @param nested the names of the nested elements in it that are no elements of their own
 * @param unnamed if the description names some parts of it, the innermost others with a value,
 *     without attributes and the inside of geometries
 * @param differentValues for an element that the description explains as text, the number of its
 *     different values; empty if there are more than {@link #MAX_DIFFERENT_VALUES}
 */
public record ElementView(
    String name,
    Optional<String> container,
    boolean found,
    List<Explanation> explanations,
    Counts counts,
    boolean geometry,
    Map<GeometryType, Long> geometries,
    List<SystemCount> systems,
    List<String> nested,
    List<UnnamedPart> unnamed,
    OptionalInt differentValues) {

  /** Up to this number the different values of a text are counted. */
  public static final int MAX_DIFFERENT_VALUES = 20;

  /** Copies the collections. */
  public ElementView {
    explanations = List.copyOf(explanations);
    Map<GeometryType, Long> ordered = new EnumMap<>(GeometryType.class);
    ordered.putAll(geometries);
    geometries = Collections.unmodifiableMap(ordered);
    systems = List.copyOf(systems);
    nested = List.copyOf(nested);
    unnamed = List.copyOf(unnamed);
  }

  /**
   * Whether the description uses or explains it.
   *
   * @return {@code false} for an element that is not described
   */
  public boolean described() {
    return !explanations.isEmpty();
  }
}
