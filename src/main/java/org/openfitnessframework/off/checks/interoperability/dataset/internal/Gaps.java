package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.util.List;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Part;

/**
 * The addresses of the objects without a value, each in one of the lists, in the order of the data.
 *
 * @param empty objects that have nothing
 * @param emptyWithReason objects where the data says why
 * @param ambiguous objects with several linked objects whose values differ
 */
public record Gaps(
    List<Part.Address> empty, List<Part.Address> emptyWithReason, List<Part.Address> ambiguous) {

  /** Of a value whose gaps nobody asked for. */
  static final Gaps UNKNOWN = new Gaps(List.of(), List.of(), List.of());

  /** Copies the lists. */
  public Gaps {
    empty = List.copyOf(empty);
    emptyWithReason = List.copyOf(emptyWithReason);
    ambiguous = List.copyOf(ambiguous);
  }
}
