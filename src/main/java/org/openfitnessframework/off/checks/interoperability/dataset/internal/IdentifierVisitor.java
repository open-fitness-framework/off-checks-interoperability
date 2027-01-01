package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.util.List;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Part;

/** Receives the identifier of every object, one after the other. */
@FunctionalInterface
public interface IdentifierVisitor {

  /**
   * The identifier of one object.
   *
   * @param object the address of the object
   * @param presence whether it has a value
   * @param values the value without spaces around it; several only if a GML object repeats the
   *     property; empty without a value
   */
  void identifier(Part.Address object, Presence presence, List<String> values);
}
