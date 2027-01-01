package org.openfitnessframework.off.checks.interoperability.e2e;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * The released {@code ofe} JAR ({@code off-engine-cli:<version>:jar:all}, copied from Maven Central
 * by the build into {@code target/ofe/ofe.jar}), started as a separate process (PROJ-3 AC-20).
 */
final class Ofe {

  private static final long TIMEOUT_SECONDS = 180;

  /**
   * The result of one process.
   *
   * @param command the arguments after {@code ofe}
   * @param code the exit code
   * @param stdout standard output
   * @param stderr standard error
   */
  record Exit(List<String> command, int code, String stdout, String stderr) {

    /**
     * Fails unless the exit code is 0.
     *
     * @return this
     */
    Exit ok() {
      if (code != 0) {
        throw new AssertionError(
            "ofe " + String.join(" ", command) + " exited " + code + ":\n" + stderr + stdout);
      }
      return this;
    }
  }

  private final Path jar;
  private final Path work;

  /**
   * The JAR the build copied.
   *
   * @param work the working directory of every process
   */
  Ofe(Path work) {
    this.jar = Path.of(property("ofe.jar")).toAbsolutePath();
    this.work = work.toAbsolutePath();
    if (!Files.isRegularFile(jar)) {
      throw new AssertionError(
          "the ofe JAR " + jar + " is missing: the build copies it before the integration tests");
    }
  }

  /**
   * Runs {@code java -jar ofe.jar <args>} in the working directory, standard input empty.
   *
   * @param args the arguments
   * @return the exit
   */
  Exit run(String... args) {
    List<String> command = new ArrayList<>();
    command.add(Path.of(System.getProperty("java.home"), "bin", "java").toString());
    command.add("-jar");
    command.add(jar.toString());
    command.addAll(List.of(args));
    try {
      Path out = Files.createTempFile(work, "stdout", ".txt");
      Path err = Files.createTempFile(work, "stderr", ".txt");
      ProcessBuilder builder =
          new ProcessBuilder(command)
              .directory(work.toFile())
              .redirectInput(ProcessBuilder.Redirect.from(nullDevice()))
              .redirectOutput(out.toFile())
              .redirectError(err.toFile());
      // no configuration from outside, and everything the engine can log
      builder.environment().keySet().removeIf(name -> name.startsWith("OFE_"));
      builder.environment().put("OFE_LOG_LEVEL", "DEBUG");
      Process process = builder.start();
      if (!process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
        process.destroyForcibly();
        throw new AssertionError("ofe " + String.join(" ", args) + " timed out");
      }
      Exit exit =
          new Exit(
              List.of(args),
              process.exitValue(),
              Files.readString(out, UTF_8),
              Files.readString(err, UTF_8));
      Files.delete(out);
      Files.delete(err);
      return exit;
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("interrupted", e);
    }
  }

  /**
   * A system property the POM sets for the integration tests.
   *
   * @param name the name
   * @return the value
   */
  static String property(String name) {
    String value = System.getProperty(name);
    if (value == null || value.isBlank()) {
      throw new AssertionError(
          "system property " + name + " is not set: run the tests through ./mvnw verify");
    }
    return value;
  }

  private static File nullDevice() {
    return new File(System.getProperty("os.name", "").startsWith("Windows") ? "NUL" : "/dev/null");
  }
}
