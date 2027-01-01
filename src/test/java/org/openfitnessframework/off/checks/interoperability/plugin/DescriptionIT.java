package org.openfitnessframework.off.checks.interoperability.plugin;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.openfitnessframework.off.checks.interoperability.e2e.ParksAndTrees;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness.Assessed;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness.Assessment;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness.RecordResult;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness.Snapshot;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness.Statement;
import org.openfitnessframework.off.core.model.ExecutionStatus;
import org.openfitnessframework.off.core.model.Outcome;
import org.openfitnessframework.off.core.model.ResultReason;

/** Checks that need descriptions and data, through the real engine (PROJ-4 AC-21, PROJ-5 AC-24). */
class DescriptionIT {

  private static final Statement ALL_LOCATED = Statement.of(SamplePlugin.definition("all-located"));
  private static final Statement OBJECT_TYPES =
      Statement.of(SamplePlugin.definition("object-types"));
  private static final Statement OBJECTS = Statement.of(SamplePlugin.definition("objects"));
  private static final String GML = "gml/dataset-description.json";

  @TempDir static Path build;
  private static EngineHarness harness;

  @TempDir Path dir;

  @BeforeAll
  static void loadTheSample() {
    harness = EngineHarness.forJar(SamplePlugin.standard().build(build));
  }

  @AfterAll
  static void close() {
    harness.close();
  }

  private Assessed assess() {
    return harness.assess(
        Assessment.of(
            Snapshot.directory(dir, ParksAndTrees.FILES.toArray(String[]::new)),
            ALL_LOCATED,
            OBJECT_TYPES));
  }

  private void change(String old, String with) throws Exception {
    Path file = dir.resolve(GML);
    String text = Files.readString(file, StandardCharsets.UTF_8);
    assertThat(text).contains(old);
    Files.writeString(file, text.replace(old, with), StandardCharsets.UTF_8);
  }

  private static String evidence(RecordResult record) {
    assertThat(record.evidence()).hasSize(1);
    return record.evidence().get(0).text().replaceAll("\\s", "");
  }

  @Test
  void aValidDescriptionGivesAValue() {
    ParksAndTrees.create(dir);

    Assessed result = assess();

    assertThat(result.record(1).status()).isEqualTo(ExecutionStatus.COMPLETED);
    assertThat(Objects.requireNonNull(result.record(1).value()).value()).isEqualTo("6");
    assertThat(result.record(0).outcome()).isEqualTo(Outcome.FAILED);
    // the address is described by its parts only
    assertThat(evidence(result.record(0)))
        .contains("\"counts\":{\"total\":22,\"met\":20,\"notAssessable\":0}")
        .contains("\"type\":\"pt:Park\",\"property\":\"address\"");
  }

  @Test
  void anInvalidDescriptionGivesNoValueAndTheSameEvidenceInEveryCheck() throws Exception {
    ParksAndTrees.create(dir);
    change("\"Quercus\": \"oak\"", "\"Quercus\": \"elm\"");
    change("\"language\": \"en\",", "");

    Assessed result = assess();

    RecordResult test = result.record(0);
    assertThat(test.outcome()).isEqualTo(Outcome.CANT_TELL);
    assertThat(test.reason()).isEqualTo(ResultReason.INCONCLUSIVE);
    RecordResult measurement = result.record(1);
    assertThat(measurement.status()).isEqualTo(ExecutionStatus.INCONCLUSIVE);
    assertThat(measurement.value()).isNull();
    for (RecordResult record : result.records()) {
      assertThat(record.limitations()).containsExactly("DESCRIPTION_INVALID");
      assertThat(evidence(record))
          .contains("\"counts\":{\"total\":2,\"met\":0,\"notAssessable\":0}")
          .contains("\"code\":\"MEMBER_MISSING\"")
          .contains("{\"place\":{\"file\":\"" + GML + "\",\"pointer\":\"\"}}")
          .contains("\"code\":\"CODE_UNKNOWN\"")
          .contains("\"pointer\":\"/objectTypes/1/properties/species/codes/Quercus\"")
          .contains("\"hints\":[]");
    }
  }

  @Test
  void aSyntaxErrorHasAPositionAndMoreErrorsThanListedAHint() throws Exception {
    ParksAndTrees.create(dir);
    change("\"language\": \"en\",", "language: en,");
    assertThat(evidence(assess().record(0)))
        .contains("{\"place\":{\"file\":\"" + GML + "\",\"line\":4,\"column\":3}}");

    StringBuilder unknown = new StringBuilder();
    for (int i = 0; i <= 100; i++) {
      unknown.append("\"m").append(i).append("\": 0, ");
    }
    change("language: en,", "\"language\": \"en\", " + unknown);
    assertThat(evidence(assess().record(0)))
        .contains("\"counts\":{\"total\":100,", "\"code\":\"MORE_ERRORS\"");
  }

  @Test
  void aSnapshotOfOneFileHasNoDescription() {
    RecordResult record =
        harness.assess(Assessment.of(Snapshot.text("a.gml", "<a/>"), ALL_LOCATED)).record(0);

    assertThat(record.limitations()).containsExactly("DESCRIPTION_INVALID");
    assertThat(evidence(record)).contains("\"code\":\"DESCRIPTION_MISSING\"");
  }

  private RecordResult objects() {
    return harness
        .assess(
            Assessment.of(
                Snapshot.directory(dir, ParksAndTrees.FILES.toArray(String[]::new)), OBJECTS))
        .record(0);
  }

  @Test
  void aCheckGetsTheSameDataFromBothFormats() {
    ParksAndTrees.create(dir);

    RecordResult record = objects();

    assertThat(record.status()).isEqualTo(ExecutionStatus.COMPLETED);
    // one park, three trees and three inspections, twice
    assertThat(Objects.requireNonNull(record.value()).value()).isEqualTo("14");
    assertThat(record.limitations()).isEmpty();
    assertThat(evidence(record)).contains("\"hints\":[]");
  }

  @Test
  void anUnreadableDatasetGivesNoValueAndListsTheErrorsOfAllFiles() throws Exception {
    ParksAndTrees.create(dir);
    Path gml = dir.resolve("gml/parks-and-trees.gml");
    String text = Files.readString(gml);
    Files.writeString(gml, text.substring(0, text.length() - 20));
    Path description = dir.resolve("geopackage/dataset-description.json");
    Files.writeString(
        description, Files.readString(description).replace("\"GS_NAME\"", "\"gs_name\""));

    RecordResult record = objects();

    assertThat(record.status()).isEqualTo(ExecutionStatus.INCONCLUSIVE);
    assertThat(record.value()).isNull();
    assertThat(record.limitations()).containsExactly("DATASET_UNREADABLE");
    assertThat(evidence(record))
        .contains("\"code\":\"COLUMN_NOT_FOUND\"", "\"code\":\"FILE_UNREADABLE\"")
        .contains("\"pointer\":\"/objectTypes/0/properties/name/from\"")
        .contains("{\"place\":{\"file\":\"gml/parks-and-trees.gml\",\"line\":");
  }
}
