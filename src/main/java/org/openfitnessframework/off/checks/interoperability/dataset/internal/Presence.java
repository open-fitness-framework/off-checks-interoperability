package org.openfitnessframework.off.checks.interoperability.dataset.internal;

/** What an object has at a place. */
public enum Presence {
  /** A value. */
  WITH_VALUE,
  /** No value, and the data says why. */
  EMPTY_WITH_REASON,
  /** No value. */
  EMPTY
}
