package org.openfitnessframework.off.checks.interoperability.dataset.internal;

/** What a pass over the data does with the positions of geometries. */
enum Positions {
  /** Nothing; they are not even loaded. */
  IGNORED,
  /** They are read, so that damaged ones are found. */
  CHECKED,
  /** They are read and converted. */
  CONVERTED
}
