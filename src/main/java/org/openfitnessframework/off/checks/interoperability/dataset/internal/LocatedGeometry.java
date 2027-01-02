package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.util.Optional;
import java.util.OptionalInt;

/**
 * What a check sees of the positions of one geometry.
 *
 * @param type its type
 * @param fit whether it can be brought into the common system
 * @param system the EPSG code of its system for {@link Fit#SYSTEM_NOT_SUPPORTED}, otherwise empty
 * @param ends the ends of a line that is {@link Fit#IN_AREA}; empty for all other types, for parts
 *     that do not follow each other, and for a curve whose positions do not include its ends
 */
public record LocatedGeometry(GeometryType type, Fit fit, OptionalInt system, Optional<Ends> ends) {

  /** Whether all positions of a geometry can be brought into the common system. */
  public enum Fit {
    /** All positions are in a supported system and in the area. */
    IN_AREA,
    /** At least a part is in a known system that is not supported. */
    SYSTEM_NOT_SUPPORTED,
    /** At least a part is in a system that is not stated or not recognised. */
    SYSTEM_UNKNOWN,
    /** At least one position is outside the area. */
    OUTSIDE_AREA,
    /** The same, but with the two numbers exchanged all positions are in the area. */
    AXES_SWAPPED,
    /** Positions are missing, or they are written in a form that is not read. */
    NOT_READABLE
  }

  /**
   * Whether it is a line, of one part or of several.
   *
   * @return {@code true} for a line, whether it has ends or not
   */
  public boolean isLine() {
    return type == GeometryType.LINE || type == GeometryType.MULTI_LINE;
  }
}
