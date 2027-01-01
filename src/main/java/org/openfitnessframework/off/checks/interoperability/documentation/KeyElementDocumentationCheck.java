package org.openfitnessframework.off.checks.interoperability.documentation;

import java.util.List;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.DatasetView;
import org.openfitnessframework.off.checks.interoperability.documentation.internal.DocumentationCheck;
import org.openfitnessframework.off.checks.interoperability.documentation.internal.ElementShares;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceWriter;

/**
 * Measures which share of the key elements of the datasets is explained.
 *
 * <p>Implements the definition {@code
 * https://open-fitness-framework.org/defs/key-element-documentation/0.1}. It produces evidence only
 * and decides nothing.
 */
public final class KeyElementDocumentationCheck extends DocumentationCheck {

  /** Creates the check; cheap and without side effects. */
  public KeyElementDocumentationCheck() {
    super(
        "key-element-documentation",
        "fd2a12570d112315798f6d4ce7eed1b371e9787fb731959a1a8998aa8f14e4de");
  }

  @Override
  protected Share measure(List<DatasetView> datasets, EvidenceWriter evidence) {
    return ElementShares.of(datasets, evidence, true);
  }
}
