package org.openfitnessframework.off.checks.interoperability.identifier;

import java.nio.file.Path;
import org.openfitnessframework.off.engine.spi.CheckResult;

/** Measures uniqueness in a process of its own and prints how long that took. */
final class IdentifierSizeRun {

  private IdentifierSizeRun() {}

  public static void main(String[] args) throws Exception {
    long start = System.nanoTime();
    CheckResult.Measurement result =
        Measured.run(new IdentifierUniquenessCheck(), Path.of(args[0]), Path.of(args[1]));
    System.out.println("milliseconds=" + (System.nanoTime() - start) / 1_000_000);
    System.out.println(result.value() + " " + result.details());
  }
}
