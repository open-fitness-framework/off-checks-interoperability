package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.util.List;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Part;

/** Receives every object of a {@link LineRequest}, one after the other. */
@FunctionalInterface
public interface LineVisitor {

  /**
   * One object, also one without a geometry or without references.
   *
   * @param type the position of its object type in {@link DatasetView#objectTypes()}
   * @param object the address of the object
   * @param geometries its geometries that are not empty, usually one; none if the description does
   *     not say where they are, or says that they are on another object
   * @param names the names that its references point to, whether such an object is in the data or
   *     not
   * @param codes its different codes, usually one; none if the request names no property with a
   *     code, if it has no value, or if linked objects have different ones
   */
  void line(
      int type,
      Part.Address object,
      List<LocatedGeometry> geometries,
      List<String> names,
      List<LineCode> codes);
}
