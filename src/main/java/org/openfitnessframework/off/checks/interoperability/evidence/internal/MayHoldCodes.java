package org.openfitnessframework.off.checks.interoperability.evidence.internal;

/** An element of a dataset description that says whether its values are codes. */
public interface MayHoldCodes {

  /**
   * Whether the values of the element are codes of a list, so that evidence may show them.
   *
   * @return {@code true} only for an element of the kind code
   */
  boolean holdsCodes();
}
