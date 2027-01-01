package org.openfitnessframework.off.checks.interoperability.dataset.internal;

/** The fixed limits of an XML file. Data exactly at a limit is read, one more stops reading. */
enum Limit {
  /** Levels of elements; the root element is level 1. */
  ELEMENT_DEPTH(100, DataRule.LIMIT_DEPTH),
  /** Attributes of one element, without namespace declarations. */
  ATTRIBUTES_PER_ELEMENT(100, DataRule.LIMIT_ATTRIBUTES),
  /** Characters of an element name, attribute name or prefix, each on its own. */
  NAME_LENGTH(1000, DataRule.LIMIT_NAME),
  /** Characters of one text or attribute value (16 Mi); comments count as texts. */
  VALUE_LENGTH(1 << 24, DataRule.LIMIT_TEXT);

  private final int value;
  private final DataRule rule;

  Limit(int value, DataRule rule) {
    this.value = value;
    this.rule = rule;
  }

  /** The largest value that is read. */
  int value() {
    return value;
  }

  /** The sentence for what exceeds it. */
  DataRule rule() {
    return rule;
  }
}
