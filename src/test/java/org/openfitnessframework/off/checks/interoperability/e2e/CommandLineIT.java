package org.openfitnessframework.off.checks.interoperability.e2e;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.openfitnessframework.off.core.canon.Digests;
import org.openfitnessframework.off.core.jose.VerifiedReport;
import org.openfitnessframework.off.core.model.AssertionRecord;
import org.openfitnessframework.off.core.model.Outcome;

/**
 * The sample plug-in with the released {@code ofe} JAR as a separate process (PROJ-3 AC-20, AC-22,
 * AC-23, AC-32), in every {@code ./mvnw verify}. This test guards the use of the engine's SQLite
 * library on the command line.
 */
class CommandLineIT {

  private static final int ROWS = 1000;

  @TempDir static Path work;
  private static Path evidence = Path.of("not created");
  private static CommandLine.Assessed assessed;
  private static VerifiedReport report;
  private static Map<String, String> before = Map.of();
  private static Map<String, String> after = Map.of();

  @BeforeAll
  static void assessAGeoPackage() throws IOException {
    Path data = Files.createDirectories(work.resolve("data"));
    evidence = Files.createDirectories(work.resolve("evidence"));
    Path file = GeoPackages.marked(data.resolve("things.gpkg"), ROWS);
    CommandLine ofe = new CommandLine(Files.createDirectories(work.resolve("ofe")));
    before = files(data);
    assessed = ofe.assess(file, evidence);
    after = files(data);
    report = ofe.reports().verify(assessed.jws());
  }

  /** The files below a folder with their digests. */
  private static Map<String, String> files(Path folder) throws IOException {
    Map<String, String> result = new TreeMap<>();
    try (Stream<Path> paths = Files.walk(folder)) {
      for (Path path : paths.filter(Files::isRegularFile).toList()) {
        result.put(
            folder.relativize(path).toString(), Digests.sha256(Files.readAllBytes(path)).value());
      }
    }
    return result;
  }

  @Test
  void theValueIsTheNumberOfRows() {
    AssertionRecord record = report.credential().offReport().assertions().get(0);

    assertThat(Objects.requireNonNull(record.value()).value()).isEqualTo("1000");
    assertThat(record.limitations()).isEmpty();
  }

  @Test
  void theFileIsReadOnlyAndStaysAsItWas() {
    SqliteProof.assertReadOnly(report);
    assertThat(before).containsOnlyKeys("things.gpkg");
    assertThat(after).isEqualTo(before);
  }

  @Test
  void theLibraryIsTheEnginesInTheVersionOfThePom() {
    SqliteProof.assertLibraryOfTheEngine(report);
  }

  @Test
  void noValueFromTheDataGetsOut() throws IOException {
    AssertionRecord record = report.credential().offReport().assertions().get(1);
    assertThat(Objects.requireNonNull(record.result()).outcome()).isEqualTo(Outcome.FAILED);
    // the evidence file, and the engine's description of it next to it
    StringBuilder stored = new StringBuilder();
    for (String name : files(evidence).keySet()) {
      stored.append(Files.readString(evidence.resolve(name), UTF_8));
    }
    String evidenceText = stored.toString();
    // the cells were looked at: two gaps per row, and hints for what is the same in every row
    assertThat(evidenceText.replaceAll("\\s", ""))
        .contains("\"counts\":{\"total\":3000,\"met\":1000,\"notAssessable\":0}")
        .contains("\"code\":\"SAME_IN_EVERY_ROW\"");

    for (String text :
        List.of(
            evidenceText,
            new String(report.payloadBytes(), UTF_8),
            assessed.exit().stdout(),
            assessed.exit().stderr())) {
      assertThat(text)
          .doesNotContainIgnoringCase(GeoPackages.MARKER)
          .doesNotContain(GeoPackages.MARKER_NUMBER);
    }
    assertThat(assessed.exit().stderr()).as("the engine's log").contains("report.issued");
  }
}
