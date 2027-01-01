package org.openfitnessframework.off.checks.interoperability.description.internal;

/** What kind of element a property is. The first kind that fits counts, in this order. */
public enum Kind {
  /** The identifier of the object: the role {@code id}. */
  IDENTIFIER,
  /** A geometry: a {@code format} that begins with {@code geometry-}. */
  GEOMETRY,
  /** A reference to another object: the role {@code reference}. */
  RELATION,
  /** A value from a list of codes. */
  CODE,
  /** A number with a unit. */
  MEASUREMENT,
  /** A date or a time. */
  TIME,
  /** Any other text, or a boolean. */
  TEXT,
  /** None of these, for example a number without a unit, a list or an object. */
  UNNAMED
}
