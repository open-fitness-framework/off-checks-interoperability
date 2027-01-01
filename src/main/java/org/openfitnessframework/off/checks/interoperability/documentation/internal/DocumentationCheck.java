package org.openfitnessframework.off.checks.interoperability.documentation.internal;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import org.openfitnessframework.off.checks.interoperability.InteroperabilityChecksInfo;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.DataReader;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.DatasetView;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.InvalidData;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.ValidData;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceLimits;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceWriter;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.ShareCheck;
import org.openfitnessframework.off.engine.spi.CheckContext;
import org.openfitnessframework.off.engine.spi.CheckResult;

/** A check with one definition that measures which share of something is explained. */
public abstract class DocumentationCheck extends ShareCheck {

  /**
   * A check.
   *
   * @param name its name in the ids of check and definition
   * @param sha256 the digest of its definition document, which never changes
   */
  protected DocumentationCheck(String name, String sha256) {
    super(name, InteroperabilityChecksInfo.VERSION, sha256);
  }

  /**
   * Counts what is explained and adds all gaps and hints to the evidence.
   *
   * @param datasets all datasets of the snapshot
   * @param evidence the evidence
   * @return the counts
   */
  protected abstract Share measure(List<DatasetView> datasets, EvidenceWriter evidence);

  @Override
  public final CheckResult execute(CheckContext context) throws IOException, InterruptedException {
    Optional<EvidenceLimits> limits = EvidenceLimits.read(context.configuration());
    if (limits.isEmpty()) {
      return EvidenceLimits.invalidConfiguration(context);
    }
    return switch (DataReader.read(context)) {
      case InvalidData invalid -> invalid.result(context, limits.get());
      case ValidData valid -> {
        EvidenceWriter evidence = new EvidenceWriter(limits.get());
        for (DatasetView dataset : valid.datasets()) {
          dataset.hints().forEach(hint -> evidence.hint(hint.finding()));
        }
        yield result(context, measure(valid.datasets(), evidence), evidence);
      }
    };
  }
}
