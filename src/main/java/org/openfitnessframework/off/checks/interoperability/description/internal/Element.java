package org.openfitnessframework.off.checks.interoperability.description.internal;

import java.util.List;
import java.util.Optional;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.MayHoldCodes;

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
 * @param prefix the text before every value of an identifier, only for an addition; for a property
 *     of a model it is in its {@link Location}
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
    Optional<String> prefix,
    List<String> nullValues,
    Optional<String> collectionId,
    List<Element> parts)
    implements MayHoldCodes {

  /** Copies the lists. */
  public Element {
    path = List.copyOf(path);
    nullValues = List.copyOf(nullValues);
    parts = List.copyOf(parts);
  }

  @Override
  public boolean holdsCodes() {
    return kind == Kind.CODE;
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

  /**
   * The entry of {@link #nullValues()} that a value is. Numbers are compared as numbers if the
   * element is one.
   *
   * @param value a value of the data, or the code of the model that it stands for
   * @return the entry, empty if the value does not stand for nothing
   */
  public Optional<String> nullValue(String value) {
    if (nullValues.contains(value)) {
      return Optional.of(value);
    }
    boolean isNumber = type.filter(t -> t.equals("number") || t.equals("integer")).isPresent();
    return isNumber
        ? Optional.of(Codes.numberInText(value)).filter(nullValues::contains)
        : Optional.empty();
  }
}
