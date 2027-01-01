package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.util.List;
import org.openfitnessframework.off.checks.interoperability.description.internal.Element;

/**
 * A value as the description defines it: a property of the model with a place in the data, which
 * may have several fields or be on a linked object, or an addition.
 *
 * @param element the property or addition
 * @param addition whether it is an addition
 * @param counts how many objects have a value
 * @param codes for an element of the kind code its codes in use, in the order of the data
 */
public record ValueView(Element element, boolean addition, Counts counts, List<CodeCount> codes) {
  /** Copies the list. */
  public ValueView {
    codes = List.copyOf(codes);
  }
}
