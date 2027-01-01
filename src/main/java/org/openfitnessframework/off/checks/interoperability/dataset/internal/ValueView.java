package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.util.List;
import java.util.Optional;
import org.openfitnessframework.off.checks.interoperability.description.internal.Element;

/**
 * A value as the description defines it: a property of the model with a place in the data, which
 * may have several fields or be on a linked object, or an addition.
 *
 * @param element the property or addition
 * @param addition whether it is an addition
 * @param elementName the name of its element in the data; empty if it has several fields or is on a
 *     linked object
 * @param prefix the text before every value of an identifier, which {@link DatasetView#identifiers}
 *     has added already
 * @param rowNumber whether it is only the number that the data format gives a row of a table, as it
 *     is in the data, without a prefix
 * @param counts how many objects have a value
 * @param codes for an element of the kind code its codes in use, in the order of the data
 * @param gaps the objects without a value, if the check asked for them when it read the data
 * @param lost for a linked value the references that name no object of this type
 */
public record ValueView(
    Element element,
    boolean addition,
    Optional<String> elementName,
    Optional<String> prefix,
    boolean rowNumber,
    Counts counts,
    List<CodeCount> codes,
    Gaps gaps,
    Optional<LostReferences> lost) {
  /** Copies the list. */
  public ValueView {
    codes = List.copyOf(codes);
  }

  /**
   * Its name in the description.
   *
   * @return the name or path of the property in the model, or of the addition in the data
   */
  public String name() {
    return String.join("/", element.path());
  }
}
