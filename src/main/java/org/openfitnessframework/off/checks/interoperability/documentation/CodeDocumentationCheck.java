package org.openfitnessframework.off.checks.interoperability.documentation;

import java.util.List;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.DatasetView;
import org.openfitnessframework.off.checks.interoperability.documentation.internal.CodeShare;
import org.openfitnessframework.off.checks.interoperability.documentation.internal.DocumentationCheck;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceWriter;

/**
 * Measures which share of the codes in use is explained.
 *
 * <p>Implements the definition {@code
 * https://open-fitness-framework.org/defs/code-documentation/0.1}. It produces evidence only and
 * decides nothing.
 */
public final class CodeDocumentationCheck extends DocumentationCheck {

  /** Creates the check; cheap and without side effects. */
  public CodeDocumentationCheck() {
    super("code-documentation", "317c92d5ee530e2a8c7ba6cd2597bda8f159286be14f185d5341d50463d4a350");
  }

  @Override
  protected Share measure(List<DatasetView> datasets, EvidenceWriter evidence) {
    return CodeShare.of(datasets, evidence);
  }
}
