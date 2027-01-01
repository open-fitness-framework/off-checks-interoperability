package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Finding;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.FindingKind;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Place;

/**
 * Something a provider should know that changes no number.
 *
 * @param code what it is about
 * @param file the file, relative to the snapshot
 * @param type the object type
 * @param element the element of the data or the property of the model
 * @param objects the number of objects it is about, if it is known
 */
public record Hint(
    Code code, String file, Optional<String> type, Optional<String> element, OptionalLong objects) {

  /** The fixed codes of hints. */
  public enum Code {
    /** A file next to the data is not mentioned in the description. */
    FILE_NOT_DESCRIBED,
    /** The data has an object type that the description does not mention. */
    OBJECT_TYPE_NOT_DESCRIBED,
    /** No object has an element that the description names. */
    PATH_NEVER_FOUND,
    /** Several objects with different values belong to the same object. */
    LINK_AMBIGUOUS
  }

  private enum Kind implements FindingKind {
    FILE_NOT_DESCRIBED(false, "The description does not mention this file; it was not opened."),
    OBJECT_TYPE_NOT_DESCRIBED(
        false, "The description does not mention this object type; it does not count."),
    OBJECT_TYPE_NOT_DESCRIBED_COUNTED(
        true, "The description does not mention this object type; it does not count."),
    PATH_NEVER_FOUND(
        false,
        "No object has this element; either it is never filled, or its name in the description is"
            + " misspelt."),
    LINK_AMBIGUOUS_COUNTED(
        true, "Several linked objects have different values for the same object; none was used.");

    private final boolean counted;
    private final String message;

    Kind(boolean counted, String message) {
      this.counted = counted;
      this.message = message;
    }

    @Override
    public String code() {
      return name().replace("_COUNTED", "");
    }

    @Override
    public String message() {
      return message;
    }

    @Override
    public List<Quantity> quantities() {
      return counted ? List.of(new Quantity("objects", "1")) : List.of();
    }
  }

  /**
   * The hint for the evidence.
   *
   * @return the finding
   */
  public Finding finding() {
    Place place = Place.file(file);
    if (type.isPresent()) {
      place = place.type(type.get());
    }
    if (element.isPresent()) {
      place = place.property(element.get());
    }
    if (objects.isEmpty()) {
      return Finding.of(Kind.valueOf(code.name()), place);
    }
    return Finding.of(Kind.valueOf(code.name() + "_COUNTED"), place)
        .measured(BigDecimal.valueOf(objects.getAsLong()));
  }
}
