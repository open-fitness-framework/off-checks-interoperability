package org.openfitnessframework.off.checks.interoperability.identifier;

import java.nio.file.Path;
import org.openfitnessframework.off.checks.interoperability.reference.CommonReferenceSystemCheck;
import org.openfitnessframework.off.engine.spi.CheckResult;

/** Runs a check of PROJ-11 in a process of its own and prints how long that took. */
final class TwoDatasetsSizeRun {

  private TwoDatasetsSizeRun() {}

  public static void main(String[] args) throws Exception {
    long start = System.nanoTime();
    CheckResult.Measurement result =
        Measured.run(
            args[0].equals("common")
                ? new CommonReferenceSystemCheck()
                : new CombinedIdentifierUniquenessCheck(),
            Path.of(args[1]),
            Path.of(args[2]));
    System.out.println("milliseconds=" + (System.nanoTime() - start) / 1_000_000);
    System.out.println(result.value() + " " + result.details());
  }
}
