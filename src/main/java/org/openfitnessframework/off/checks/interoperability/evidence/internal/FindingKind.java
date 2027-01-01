package org.openfitnessframework.off.checks.interoperability.evidence.internal;

import java.util.List;

/**
 * One kind of gap or hint. A check lists its kinds in one enum, so that the codes, sentences,
 * quantities and units that can appear in its evidence are fixed in the code. The name of the enum
 * constant is the code ({@code UPPER_SNAKE_CASE}).
 */
public interface FindingKind {

  /**
   * The code: the name of the enum constant.
   *
   * @return the code
   */
  String name();

  /**
   * The message, an English sentence. {@code {name}}, {@code {number}} and {@code {address}} are
   * places for a {@link Part} of that type, filled in order. Findings with the same code and the
   * same filled message form one group, so a part belongs here only if it is the same for the whole
   * group; what differs per occurrence belongs in its {@link Place}.
   *
   * @return the sentence with its places
   */
  String message();

  /**
   * What is measured for each occurrence, in the order in which the check passes the numbers.
   *
   * @return the quantities, empty for none
   */
  default List<Quantity> quantities() {
    return List.of();
  }

  /**
   * A measured quantity.
   *
   * @param name its name in the evidence, for example {@code distance}
   * @param unit its unit, for example {@code m}
   */
  record Quantity(String name, String unit) {}
}
