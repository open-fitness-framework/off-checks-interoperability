package org.openfitnessframework.off.checks.interoperability.crossing.internal;

import java.util.Optional;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.ShownCode;

/**
 * The class of a link.
 *
 * @param inUse the code of the data; empty if the link has no value, or several different ones
 * @param shared the code of the pinned model that it stands for; empty if it has no shared meaning
 */
record LinkClass(Optional<ShownCode> inUse, Optional<Shared> shared) {

  /** The class of a link without a value. */
  static final LinkClass MISSING = new LinkClass(Optional.empty(), Optional.empty());

  /**
   * A code that the pinned model lists.
   *
   * @param code the whole code, to compare it
   * @param shown the code as evidence shows it
   */
  record Shared(String code, ShownCode shown) {}
}
