package org.openfitnessframework.off.checks.interoperability.completeness;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import org.openfitnessframework.off.checks.interoperability.InteroperabilityChecksInfo;
import org.openfitnessframework.off.checks.interoperability.completeness.internal.MandatoryShare;
import org.openfitnessframework.off.checks.interoperability.completeness.internal.NamedModels;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.DataReader;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.DatasetView;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.InvalidData;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.ValidData;
import org.openfitnessframework.off.checks.interoperability.description.internal.InvalidDescription;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceLimits;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceWriter;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.ShareCheck;
import org.openfitnessframework.off.core.model.ArtifactRef;
import org.openfitnessframework.off.core.model.ExecutionStatus;
import org.openfitnessframework.off.engine.spi.CheckContext;
import org.openfitnessframework.off.engine.spi.CheckResult;

/**
 * Measures which share of the mandatory values of one or more data models a dataset has.
 *
 * <p>Implements the definition {@code
 * https://open-fitness-framework.org/defs/mandatory-element-completeness/0.1}. Its parameter names
 * the models as pinned files. It produces evidence only and decides nothing.
 */
public final class MandatoryElementCompletenessCheck extends ShareCheck {

  /** Creates the check; cheap and without side effects. */
  public MandatoryElementCompletenessCheck() {
    super(
        "mandatory-element-completeness",
        InteroperabilityChecksInfo.VERSION,
        "07d99e8ffcc2b6d600ca41a8509b2981ab4e05446ad8fe8932bd7554d9d30404");
  }

  @Override
  public CheckResult execute(CheckContext context) throws IOException, InterruptedException {
    Optional<EvidenceLimits> limits = EvidenceLimits.read(context.configuration());
    if (limits.isEmpty()) {
      return EvidenceLimits.invalidConfiguration(context);
    }
    Optional<List<ArtifactRef>> references = NamedModels.references(context.parameters());
    if (references.isEmpty()) {
      return CheckResult.measurement(ExecutionStatus.ERROR)
          .withLimitations(List.of(NamedModels.PARAMETERS_INVALID));
    }
    NamedModels models = NamedModels.read(context, references.get());
    if (!models.unusable().isEmpty()) {
      return InvalidDescription.noValue(
          context, limits.get(), NamedModels.MODEL_UNUSABLE, models.unusable(), Optional.empty());
    }
    return switch (DataReader.read(context, models::isMandatory)) {
      case InvalidData invalid -> invalid.result(context, limits.get());
      case ValidData valid -> {
        EvidenceWriter evidence = new EvidenceWriter(limits.get());
        for (DatasetView dataset : valid.datasets()) {
          dataset.hints().forEach(hint -> evidence.hint(hint.finding()));
        }
        yield result(context, MandatoryShare.of(models, valid.datasets(), evidence), evidence);
      }
    };
  }
}
