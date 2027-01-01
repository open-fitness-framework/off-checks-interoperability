package org.openfitnessframework.off.checks.interoperability.plugin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.openfitnessframework.off.checks.interoperability.e2e.GeoPackages;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness.Artifact;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness.Assessed;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness.Assessment;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness.RecordResult;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness.Snapshot;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness.Statement;
import org.openfitnessframework.off.core.canon.Jcs;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.model.ArtifactRef;
import org.openfitnessframework.off.core.model.Digest;
import org.openfitnessframework.off.core.model.EvidenceRole;
import org.openfitnessframework.off.core.model.ExecutionStatus;
import org.openfitnessframework.off.core.model.Outcome;
import org.openfitnessframework.off.core.value.TypedValue;
import org.openfitnessframework.off.core.value.ValueType;
import org.openfitnessframework.off.engine.registry.CheckSource;
import org.openfitnessframework.off.engine.registry.RegisteredCheck;

/**
 * The sample plug-in, packaged as a JAR, through the real engine (PROJ-3 AC-14 to AC-19, AC-25,
 * AC-29, EC-4 to EC-6, EC-10). Each test states only its snapshot, statements, artifacts and the
 * records it expects.
 */
class EngineHarnessIT {

  private static final ArtifactRef CONTAINS_WORD = SamplePlugin.definition("contains-word");
  private static final ArtifactRef LISTED_WORDS = SamplePlugin.definition("contains-listed-words");
  private static final ArtifactRef ROW_COUNT = SamplePlugin.definition("row-count");
  private static final ArtifactRef NUMBERS_ONLY = SamplePlugin.definition("numbers-only");
  private static final Artifact FRUIT_WORDS =
      Artifact.text("https://example.org/artifacts/fruit-words", "apple pear plum");
  private static final Artifact COLOR_WORDS =
      Artifact.text("https://example.org/artifacts/color-words", "red green blue");

  @TempDir static Path build;
  private static Path sampleJar = Path.of("not built");
  private static EngineHarness harness;

  @BeforeAll
  static void loadTheSample() {
    sampleJar = SamplePlugin.standard().build(build);
    harness = EngineHarness.forJar(sampleJar);
  }

  @AfterAll
  static void close() {
    harness.close();
  }

  private static Statement word(String word) {
    return Statement.of(CONTAINS_WORD, "{\"word\": \"" + word + "\"}");
  }

  private static Statement listed(Artifact list) {
    return Statement.of(LISTED_WORDS, "{\"wordList\": " + list.refJson() + "}");
  }

  /** The evidence without its line breaks and blanks. */
  private static String compact(EngineHarness.Evidence evidence) {
    return evidence.text().replaceAll("\\s", "");
  }

  private static String details(RecordResult record) {
    JsonObject details = Objects.requireNonNull(record.details());
    return new String(Jcs.write(details).value(), StandardCharsets.UTF_8);
  }

  @Test
  void everyCheckOfTheManifestIsRegisteredFromThePluginJar() {
    assertThat(harness.registry().checks())
        .extracting(RegisteredCheck::id)
        .containsExactly(
            SamplePlugin.SAMPLE_CHECK,
            SamplePlugin.GEOPACKAGE_CHECK,
            SamplePlugin.MISBEHAVING_CHECK,
            SamplePlugin.OBJECT_TYPES_CHECK);
    assertThat(harness.registry().checks())
        .extracting(RegisteredCheck::source)
        .containsOnly(CheckSource.plugin(sampleJar.getFileName().toString()));
    assertThat(harness.registry().checks().get(0).source())
        .hasToString("plug-in " + sampleJar.getFileName());
  }

  @Test
  void aSnapshotThatMeetsTheDefinitionPassesAndOneThatDoesNotFails() {
    Assessed meets =
        harness.assess(Assessment.of(Snapshot.text("a.txt", "A green apple."), word("apple")));
    Assessed misses =
        harness.assess(Assessment.of(Snapshot.text("a.txt", "A red door."), word("apple")));

    assertThat(meets.record(0).outcome()).isEqualTo(Outcome.PASSED);
    assertThat(misses.record(0).outcome()).isEqualTo(Outcome.FAILED);
  }

  @Test
  void theRecordCarriesItsDefinitionAndDetails() {
    RecordResult record =
        harness
            .assess(Assessment.of(Snapshot.text("a.txt", "A green apple."), word("apple")))
            .record(0);

    assertThat(record.id()).isEqualTo("s1");
    assertThat(record.definition()).isEqualTo(CONTAINS_WORD);
    assertThat(details(record)).isEqualTo("{\"files\":1,\"missing\":0}");
    assertThat(record.evidence()).isEmpty();
  }

  @Test
  void aMeasurementHasAValueAUnitAndDetails(@TempDir Path data) {
    Path file = GeoPackages.numbers(data.resolve("numbers.gpkg"), 12);

    RecordResult record =
        harness.assess(Assessment.of(Snapshot.file(file), Statement.of(ROW_COUNT))).record(0);

    assertThat(record.outcome()).isNull();
    assertThat(record.status()).isEqualTo(ExecutionStatus.COMPLETED);
    assertThat(record.value())
        .isEqualTo(new TypedValue(ValueType.INTEGER, "12", "http://qudt.org/vocab/unit/UNITLESS"));
    assertThat(details(record)).contains("\"rows\":\"12\"");
  }

  @Test
  void theEvidenceIsStoredWithTheRecord(@TempDir Path data) {
    Path numbers = GeoPackages.numbers(data.resolve("numbers.gpkg"), 3);
    Path marked = GeoPackages.marked(data.resolve("marked.gpkg"), 3);

    RecordResult met =
        harness.assess(Assessment.of(Snapshot.file(numbers), Statement.of(NUMBERS_ONLY))).record(0);
    RecordResult gaps =
        harness.assess(Assessment.of(Snapshot.file(marked), Statement.of(NUMBERS_ONLY))).record(0);

    assertThat(met.outcome()).isEqualTo(Outcome.PASSED);
    assertThat(met.evidence())
        .singleElement()
        .satisfies(e -> {
          assertThat(e.mediaType()).isEqualTo("application/json");
          assertThat(e.role()).isEqualTo(EvidenceRole.LOG);
          assertThat(compact(e))
              .contains("\"counts\":{\"total\":9,\"met\":9,\"notAssessable\":0}", "\"gaps\":[]")
              .endsWith("\"truncated\":false}");
        });
    assertThat(gaps.outcome()).isEqualTo(Outcome.FAILED);
    assertThat(compact(gaps.evidence().get(0)))
        .contains("\"code\":\"NOT_A_NUMBER\"", "\"file\":\"marked.gpkg\"", "\"object\":1")
        .doesNotContain(GeoPackages.MARKER);
  }

  @Test
  void theLimitsOfTheCheckConfigurationApplyAndAWrongOneGivesNoValue(@TempDir Path data) {
    Path marked = GeoPackages.marked(data.resolve("marked.gpkg"), 3);
    Assessment assessment =
        Assessment.of(Snapshot.file(marked), Statement.of(NUMBERS_ONLY), Statement.of(ROW_COUNT));

    Assessed limited =
        harness.assess(
            assessment.withCheckConfiguration(
                SamplePlugin.GEOPACKAGE_CHECK, "{\"maxOccurrencesPerGroup\": 2}"));
    Assessed wrong =
        harness.assess(
            assessment.withCheckConfiguration(
                SamplePlugin.GEOPACKAGE_CHECK, "{\"maxGroups\": 10001}"));

    assertThat(limited.record(0).outcome()).isEqualTo(Outcome.FAILED);
    assertThat(compact(limited.record(0).evidence().get(0))).contains("\"truncated\":true");
    assertThat(wrong.record(0).outcome()).isEqualTo(Outcome.CANT_TELL);
    assertThat(wrong.record(1).value()).isNull();
    assertThat(wrong.records())
        .allSatisfy(
            r -> assertThat(r.limitationCodes()).containsExactly("CHECK_CONFIGURATION_INVALID"));
  }

  @Test
  void aFileThatIsNoWholeGeoPackageGivesNoValueAndTheNextOneIsRead(@TempDir Path data)
      throws Exception {
    Path good = GeoPackages.marked(data.resolve("good.gpkg"), 1000);
    byte[] bytes = Files.readAllBytes(good);
    Map<String, byte[]> broken = new LinkedHashMap<>();
    broken.put("empty.gpkg", new byte[0]);
    broken.put("text.gpkg", "no database".repeat(1000).getBytes(StandardCharsets.UTF_8));
    for (int length : new int[] {50, 100, 4096, 5000, bytes.length / 2, bytes.length - 1}) {
      broken.put("cut-" + length + ".gpkg", Arrays.copyOf(bytes, length));
    }

    for (Map.Entry<String, byte[]> e : broken.entrySet()) {
      Path file = Files.write(data.resolve(e.getKey()), e.getValue());
      Assessed result =
          harness.assess(
              Assessment.of(
                  Snapshot.file(file), Statement.of(ROW_COUNT), Statement.of(NUMBERS_ONLY)));
      assertThat(result.record(0).value()).as(e.getKey()).isNull();
      assertThat(result.record(1).outcome()).as(e.getKey()).isEqualTo(Outcome.CANT_TELL);
      assertThat(result.records())
          .as(e.getKey())
          .allSatisfy(
              r -> assertThat(r.limitationCodes()).containsExactly("GEOPACKAGE_UNREADABLE"));
    }
    assertThat(
            harness
                .assess(Assessment.of(Snapshot.file(good), Statement.of(ROW_COUNT)))
                .record(0)
                .value())
        .isNotNull();
  }

  @Test
  void evidenceThatCannotBeWrittenFailsTheCheckAndIsNotReferenced() {
    RecordResult record =
        harness
            .assess(
                Assessment.of(
                    Snapshot.text("a.txt", "x"),
                    Statement.of(SamplePlugin.definition("no-output"))))
            .record(0);

    assertThat(record.outcome()).isEqualTo(Outcome.CANT_TELL);
    assertThat(record.limitationCodes()).containsExactly("CHECK_FAILED");
    assertThat(record.evidence()).isEmpty();
  }

  @Test
  void theCheckReadsTheArtifactNamedInItsParameters() {
    Snapshot snapshot = Snapshot.text("a.txt", "An apple, a pear and a plum.");
    Assessed result =
        harness.assess(
            Assessment.of(snapshot, listed(FRUIT_WORDS), listed(COLOR_WORDS))
                .withArtifacts(FRUIT_WORDS, COLOR_WORDS));

    assertThat(result.record(0).outcome()).isEqualTo(Outcome.PASSED);
    assertThat(result.record(1).outcome()).isEqualTo(Outcome.FAILED);
  }

  @Test
  void aDirectorySnapshotHandsOnlyTheListedFilesToTheCheck(@TempDir Path data) throws Exception {
    Files.createDirectories(data.resolve("sub"));
    Files.writeString(data.resolve("a.txt"), "red", StandardCharsets.UTF_8);
    Files.writeString(data.resolve("sub/b.txt"), "green", StandardCharsets.UTF_8);
    Files.writeString(data.resolve("c.txt"), "apple", StandardCharsets.UTF_8);

    Assessed listedOnly =
        harness.assess(
            Assessment.of(Snapshot.directory(data, "a.txt", "sub/b.txt"), word("apple")));
    Assessed all =
        harness.assess(
            Assessment.of(Snapshot.directory(data, "a.txt", "c.txt", "sub/b.txt"), word("apple")));

    assertThat(listedOnly.record(0).outcome()).isEqualTo(Outcome.FAILED);
    assertThat(all.record(0).outcome()).isEqualTo(Outcome.PASSED);
  }

  @Test
  void aCheckThatRunsPastItsTimeoutIsCantTellWithCheckTimeout() {
    RecordResult record =
        harness
            .assess(
                Assessment.of(
                        Snapshot.text("a.txt", "x"), Statement.of(SamplePlugin.definition("slow")))
                    .withCheckTimeout(Duration.ofMillis(500)))
            .record(0);

    assertThat(record.outcome()).isEqualTo(Outcome.CANT_TELL);
    assertThat(record.limitationCodes()).containsExactly("CHECK_TIMEOUT");
  }

  @Test
  void aStatementWithoutRegisteredCheckIsUntestedWithNoCheck() {
    ArtifactRef unknown =
        new ArtifactRef("https://example.org/defs/sample/unknown/1.0", CONTAINS_WORD.digest());
    RecordResult record =
        harness.assess(Assessment.of(Snapshot.text("a.txt", "x"), Statement.of(unknown))).record(0);

    assertThat(record.outcome()).isEqualTo(Outcome.UNTESTED);
    assertThat(record.limitationCodes()).containsExactly("NO_CHECK");
  }

  @Test
  void aDefinitionWithAnotherDigestIsUntestedWithNoCheck() {
    ArtifactRef otherDigest =
        new ArtifactRef(CONTAINS_WORD.id(), new Digest("sha-256", "0".repeat(64)));
    RecordResult record =
        harness
            .assess(
                Assessment.of(
                    Snapshot.text("a.txt", "apple"),
                    Statement.of(otherDigest, "{\"word\": \"apple\"}")))
            .record(0);

    assertThat(record.outcome()).isEqualTo(Outcome.UNTESTED);
    assertThat(record.limitationCodes()).containsExactly("NO_CHECK");
  }

  @Test
  void aCheckThatThrowsOrReturnsNullIsCantTellWithCheckFailed() {
    Assessed result =
        harness.assess(
            Assessment.of(
                Snapshot.text("a.txt", "x"),
                Statement.of(SamplePlugin.definition("throws")),
                Statement.of(SamplePlugin.definition("returns-null"))));

    for (RecordResult record : result.records()) {
      assertThat(record.outcome()).isEqualTo(Outcome.CANT_TELL);
      assertThat(record.limitationCodes()).containsExactly("CHECK_FAILED");
    }
  }

  @Test
  void theSameInputGivesTheSamePayload() {
    Assessment assessment =
        Assessment.of(Snapshot.text("a.txt", "A green apple."), word("apple"), listed(FRUIT_WORDS))
            .withArtifacts(FRUIT_WORDS);

    byte[] first = harness.assess(assessment).payload();
    byte[] second = harness.assess(assessment).payload();
    byte[] otherHarness;
    try (EngineHarness again = EngineHarness.forJar(sampleJar)) {
      otherHarness = again.assess(assessment).payload();
    }

    assertThat(second).isEqualTo(first);
    assertThat(otherHarness).isEqualTo(first);
  }

  @Test
  void aJarTheEngineRefusesFailsWithTheEnginesCodes(@TempDir Path dir) {
    Path broken =
        BrokenSamples.all().stream()
            .filter(v -> v.name().equals("definition-bytes-changed"))
            .findFirst()
            .orElseThrow()
            .model()
            .build(dir);

    assertThatThrownBy(() -> EngineHarness.forJar(broken))
        .isInstanceOf(AssertionError.class)
        .hasMessageContaining("DEFINITION_DIGEST_MISMATCH")
        .hasMessageContaining("definition-bytes-changed.jar");
  }

  @Test
  void aMissingJarNamesTheJarAndThePhaseThatBuildsIt(@TempDir Path dir) {
    Path missing = dir.resolve("off-checks-interoperability-0.0.0.jar");

    assertThatThrownBy(() -> EngineHarness.forJar(missing))
        .isInstanceOf(AssertionError.class)
        .hasMessageContaining(missing.toString())
        .hasMessageContaining("phase package");
  }
}
