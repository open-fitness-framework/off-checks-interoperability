package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import org.openfitnessframework.off.checks.interoperability.evidence.internal.Place;

/** Receives every geometry of a dataset with its positions, one after the other. */
@FunctionalInterface
public interface PositionVisitor {

  /**
   * One geometry that is not empty.
   *
   * @param place its file, object type, property and object
   * @param geometry whether it fits the common system, and its ends
   */
  void geometry(Place place, LocatedGeometry geometry);
}
