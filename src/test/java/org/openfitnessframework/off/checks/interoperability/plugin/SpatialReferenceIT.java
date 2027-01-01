package org.openfitnessframework.off.checks.interoperability.plugin;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.openfitnessframework.off.checks.interoperability.e2e.ParksAndTrees;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness.Assessment;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness.RecordResult;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness.Snapshot;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness.Statement;
import org.openfitnessframework.off.core.json.JsonString;
import org.openfitnessframework.off.core.model.ArtifactRef;
import org.openfitnessframework.off.core.model.ExecutionStatus;

/** The check of PROJ-7 from the packaged JAR, through the real engine (AC-6 to AC-9). */
class SpatialReferenceIT {

  private static final ArtifactRef DEFINITION =
      PinnedDefinitions.MAIN.stream()
          .filter(d -> d.id().contains("/spatial-reference-consistency/"))
          .findFirst()
          .orElseThrow();

  private static EngineHarness harness;

  @TempDir Path dir;

  @BeforeAll
  static void load() {
    harness = EngineHarness.forPackagedJar();
  }

  @AfterAll
  static void close() {
    harness.close();
  }

  /** The record of one of the two datasets of the example. */
  private RecordResult assess(String dataset) {
    String[] files =
        ParksAndTrees.FILES.stream()
            .filter(f -> f.startsWith(dataset + "/"))
            .map(f -> f.substring(dataset.length() + 1))
            .toArray(String[]::new);
    return harness
        .assess(
            Assessment.of(
                Snapshot.directory(dir.resolve(dataset), files), Statement.of(DEFINITION)))
        .record(0);
  }

  private void change(String dataset, String old, String with) throws Exception {
    Path file = dir.resolve(dataset).resolve("dataset-description.json");
    String text = Files.readString(file);
    assertThat(text).contains(old);
    Files.writeString(file, text.replace(old, with));
  }

  private static String evidence(RecordResult record) {
    assertThat(record.evidence()).hasSize(1);
    return record.evidence().getFirst().text().replaceAll("\\s", "");
  }

  private static void assertResult(RecordResult record, String value, String met) {
    assertThat(record.status()).isEqualTo(ExecutionStatus.COMPLETED);
    assertThat(Objects.requireNonNull(record.value()).value()).isEqualTo(value);
    assertThat(Objects.requireNonNull(record.details()).members())
        .isEqualTo(
            Map.of(
                "geometries", new JsonString("4"),
                "geometriesInStatedSystem", new JsonString(met)));
  }

  @Test
  void bothFormatsOfTheExampleGiveTheSame() throws Exception {
    ParksAndTrees.create(dir);
    for (String dataset : List.of("gml", "geopackage")) {
      RecordResult record = assess(dataset);
      assertResult(record, "1", "4");
      assertThat(evidence(record)).contains("\"gaps\":[]", "\"hints\":[]");

      change(dataset, "EPSG/0/25832", "EPSG/0/4258");
      record = assess(dataset);
      assertResult(record, "0", "0");
      assertThat(evidence(record))
          .containsOnlyOnce("\"code\":")
          .contains("statesEPSG4258,thegeometryusesEPSG25832.\",\"count\":4,");

      change(dataset, "\"crs\": \"http://www.opengis.net/def/crs/EPSG/0/4258\",", "");
      record = assess(dataset);
      assertResult(record, "0", "0");
      assertThat(evidence(record)).contains("\"code\":\"CRS_NOT_STATED\"", "\"count\":4,");
    }
  }

  @Test
  void withoutAGeometryTheRecordHasNoValue() throws Exception {
    ParksAndTrees.create(dir);
    Path gml = dir.resolve("gml/parks-and-trees.gml");
    Files.writeString(
        gml, Files.readString(gml).replaceAll("<gml:pos(List)?>[^<]*", "<gml:pos$1>"));

    RecordResult record = assess("gml");

    assertThat(record.status()).isEqualTo(ExecutionStatus.INAPPLICABLE);
    assertThat(record.value()).isNull();
    assertThat(record.limitations()).containsExactly("NOTHING_TO_ASSESS");
  }

  @Test
  void invalidInputGivesTheSharedAnswer() throws Exception {
    ParksAndTrees.create(dir);
    change("gml", "\"language\": \"en\",", "");
    RecordResult description = assess("gml");
    assertThat(description.status()).isEqualTo(ExecutionStatus.INCONCLUSIVE);
    assertThat(description.value()).isNull();
    assertThat(description.limitations()).containsExactly("DESCRIPTION_INVALID");
    assertThat(evidence(description)).contains("\"code\":\"MEMBER_MISSING\"");

    Files.writeString(dir.resolve("geopackage/green.gpkg"), "no GeoPackage");
    RecordResult dataset = assess("geopackage");
    assertThat(dataset.status()).isEqualTo(ExecutionStatus.INCONCLUSIVE);
    assertThat(dataset.value()).isNull();
    assertThat(dataset.limitations()).containsExactly("DATASET_UNREADABLE");
    assertThat(evidence(dataset)).contains("\"file\":\"green.gpkg\"");
  }
}
