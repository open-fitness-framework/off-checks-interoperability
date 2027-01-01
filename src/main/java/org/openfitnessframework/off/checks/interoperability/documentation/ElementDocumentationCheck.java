package org.openfitnessframework.off.checks.interoperability.documentation;

import java.util.List;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.DatasetView;
import org.openfitnessframework.off.checks.interoperability.documentation.internal.DocumentationCheck;
import org.openfitnessframework.off.checks.interoperability.documentation.internal.ElementShares;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceWriter;

/**
 * Measures which share of all elements of the datasets is explained.
 *
 * <p>Implements the definition {@code
 * https://open-fitness-framework.org/defs/element-documentation/0.1}. It produces evidence only and
 * decides nothing.
 */
public final class ElementDocumentationCheck extends DocumentationCheck {

  /** Creates the check; cheap and without side effects. */
  public ElementDocumentationCheck() {
    super(
        "element-documentation",
        "f8ab79c770497e9d6296cf25bc4645c874f4b02ccfa0b573c7efc1656ddb6f94");
  }

  @Override
  protected Share measure(List<DatasetView> datasets, EvidenceWriter evidence) {
    return ElementShares.of(datasets, evidence, false);
  }
}
