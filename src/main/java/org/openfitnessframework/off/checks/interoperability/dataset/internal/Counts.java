package org.openfitnessframework.off.checks.interoperability.dataset.internal;

/**
 * How many objects have a value. The three numbers add up to the number of objects of the type.
 *
 * @param withValue objects with a value
 * @param emptyWithReason objects without a value where the data says why
 * @param empty all other objects
 */
public record Counts(long withValue, long emptyWithReason, long empty) {

  /**
   * The number of objects of the type.
   *
   * @return the sum
   */
  public long objects() {
    return withValue + emptyWithReason + empty;
  }
}
