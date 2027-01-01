package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.util.List;
import java.util.OptionalInt;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Place;

/** Receives every geometry of a dataset, one after the other. */
@FunctionalInterface
public interface GeometryVisitor {

  /**
   * One geometry that is not empty.
   *
   * @param place its file, object type, property and object
   * @param systems the EPSG codes of its reference systems in ascending order, usually one; several
   *     only if its parts use different ones. An empty entry, always the last, stands for a system
   *     that is not recognised or not stated
   */
  void geometry(Place place, List<OptionalInt> systems);
}
