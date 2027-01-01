package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.util.List;
import org.openfitnessframework.off.checks.interoperability.description.internal.Element;

/**
 * What the description uses an element of the data for.
 *
 * @param element the property of a model, or the addition
 * @param names what the data calls it: all forms of the names of its elements, with and without
 *     path and prefix. Of a linked value these are the elements that hold it, not the link
 */
public record Explanation(Element element, List<String> names) {
  /** Copies the list. */
  public Explanation {
    names = List.copyOf(names);
  }
}
