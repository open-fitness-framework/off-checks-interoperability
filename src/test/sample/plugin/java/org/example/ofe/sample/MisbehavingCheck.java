package org.example.ofe.sample;

import java.nio.file.Files;
import java.time.Duration;
import java.util.List;
import org.example.ofe.sample.evidence.internal.EvidenceLimits;
import org.example.ofe.sample.evidence.internal.EvidenceWriter;
import org.jspecify.annotations.Nullable;
import org.openfitnessframework.off.core.model.Outcome;
import org.openfitnessframework.off.engine.spi.CheckContext;
import org.openfitnessframework.off.engine.spi.CheckResult;

/**
 * A sample check that misbehaves on purpose: it runs past its deadline ({@code slow}), throws
 * ({@code throws}), finds its output folder gone when it writes evidence ({@code no-output}) or returns {@code null} ({@code returns-null}), so that the tests see how the
 * engine records it.
 */
public final class MisbehavingCheck extends CatalogCheck {

  static final String SLOW = "https://example.org/defs/sample/slow/1.0";
  static final String THROWS = "https://example.org/defs/sample/throws/1.0";

  static final String NO_OUTPUT = "https://example.org/defs/sample/no-output/1.0";

  /** Creates the check. */
  public MisbehavingCheck() {}

  @Override
  @SuppressWarnings("NullAway") // returning null is the point of returns-null
  public @Nullable CheckResult execute(CheckContext context) throws Exception {
    if (is(context.definitionRef(), SLOW)) {
      try {
        Thread.sleep(Duration.ofSeconds(60));
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
      return CheckResult.test(Outcome.PASSED);
    }
    if (is(context.definitionRef(), THROWS)) {
      throw new IllegalStateException("the sample check fails on purpose");
    }
    if (is(context.definitionRef(), NO_OUTPUT)) {
      Files.delete(context.outputDirectory());
      EvidenceWriter evidence = new EvidenceWriter(EvidenceLimits.read(null).orElseThrow());
      return CheckResult.test(Outcome.PASSED).withEvidence(List.of(evidence.write(context)));
    }
    return null;
  }
}
