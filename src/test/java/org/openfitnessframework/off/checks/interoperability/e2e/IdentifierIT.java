package org.openfitnessframework.off.checks.interoperability.e2e;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness.Assessed;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness.Assessment;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness.RecordResult;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness.Snapshot;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness.Statement;
import org.openfitnessframework.off.checks.interoperability.plugin.PinnedDefinitions;
import org.openfitnessframework.off.checks.interoperability.plugin.PluginJar;
import org.openfitnessframework.off.core.definition.DefinitionEntry;
import org.openfitnessframework.off.core.jose.VerifiedReport;
import org.openfitnessframework.off.core.json.JsonString;
import org.openfitnessframework.off.core.model.ArtifactRef;
import org.openfitnessframework.off.core.model.AssertionRecord;
import org.openfitnessframework.off.core.model.ExecutionStatus;

/** The checks of identifiers from the packaged JAR, through the engine (PROJ-6 AC-12 to AC-14). */
class IdentifierIT {

  private static final ArtifactRef COMPLETENESS = pinned("identifier-completeness");
  private static final ArtifactRef UNIQUENESS = pinned("identifier-uniqueness");
  private static final Path JAR = Path.of(Ofe.property("plugin.jar"));

  private static EngineHarness harness;

  @TempDir Path dir;

  private static ArtifactRef pinned(String name) {
    return PinnedDefinitions.MAIN.stream()
        .filter(d -> d.id().endsWith("/" + name + "/0.1"))
        .findFirst()
        .orElseThrow();
  }

  @BeforeAll
  static void loadTheJar() {
    harness = EngineHarness.forPackagedJar();
  }

  @AfterAll
  static void close() {
    harness.close();
  }

  private Assessed assess(String dataset) {
    String[] files =
        ParksAndTrees.FILES.stream()
            .filter(f -> f.startsWith(dataset + "/"))
            .map(f -> f.substring(dataset.length() + 1))
            .toArray(String[]::new);
    return harness.assess(
        Assessment.of(
            Snapshot.directory(dir.resolve(dataset), files),
            Statement.of(COMPLETENESS),
            Statement.of(UNIQUENESS)));
  }

  private static String value(RecordResult record) {
    return Objects.requireNonNull(record.value()).value();
  }

  private static String evidence(RecordResult record) {
    assertThat(record.evidence()).hasSize(1);
    return record.evidence().getFirst().text().replaceAll("\\s", "");
  }

  /** The counts of the evidence, and the number of gaps of every kind. */
  private static List<String> gaps(RecordResult record) {
    String evidence = evidence(record);
    String gaps = evidence.substring(0, evidence.indexOf("\"gapsOmitted\""));
    return java.util.regex.Pattern.compile("\"(code|count|counts|total|met)\":[^,]*")
        .matcher(gaps)
        .results()
        .map(java.util.regex.MatchResult::group)
        .toList();
  }

  private void change(String file, String old, String with) throws IOException {
    Path path = dir.resolve(file);
    String text = Files.readString(path, UTF_8);
    assertThat(text).contains(old);
    Files.writeString(path, text.replace(old, with), UTF_8);
  }

  private void assertSame(Assessed geoPackage, Assessed gml) {
    for (int i = 0; i < 2; i++) {
      assertThat(geoPackage.record(i).status()).isEqualTo(ExecutionStatus.COMPLETED);
      assertThat(value(geoPackage.record(i))).isEqualTo(value(gml.record(i)));
      assertThat(geoPackage.record(i).details()).isEqualTo(gml.record(i).details());
      assertThat(gaps(geoPackage.record(i))).isEqualTo(gaps(gml.record(i)));
    }
  }

  @Test
  void parksAndTreesGiveTheSameInBothFormats() throws Exception {
    ParksAndTrees.create(dir);

    Assessed geoPackage = assess("geopackage");
    assertSame(geoPackage, assess("gml"));
    // the inspections have neither a geometry nor an identifier
    assertThat(value(geoPackage.record(0))).isEqualTo("1");
    assertThat(Objects.requireNonNull(geoPackage.record(0).details()).members())
        .containsEntry("objects", new JsonString("4"))
        .containsEntry("withIdentifier", new JsonString("4"));
    assertThat(value(geoPackage.record(1))).isEqualTo("1");
    assertThat(evidence(geoPackage.record(1))).contains("\"gaps\":[]");

    // the same with gaps: no place for the identifier of a park, and the sponsor of all trees as a
    // further identifier
    change("geopackage/dataset-description.json", "\"from\": \"GS_NO\"", "\"from\": \"\"");
    change("gml/dataset-description.json", "\"from\": \"pt:registerNumber\"", "\"from\": \"\"");
    String sponsor = "\"description\": \"The person or club that paid for the tree.\"";
    for (String dataset : List.of("geopackage", "gml")) {
      change(
          dataset + "/dataset-description.json",
          sponsor,
          sponsor + ", \"x-ogc-role\": \"id\", \"prefix\": \"club-\"");
    }
    geoPackage = assess("geopackage");
    assertSame(geoPackage, assess("gml"));
    assertThat(value(geoPackage.record(0))).isEqualTo("0.75");
    assertThat(value(geoPackage.record(1))).isEqualTo("0.5");
    assertThat(evidence(geoPackage.record(0))).contains("\"IDENTIFIER_NOT_DESCRIBED\"");
    assertThat(evidence(geoPackage.record(1)))
        .contains("\"NOT_UNIQUE_IN_TYPE\"", "\"value\":3")
        .doesNotContain("club-", "Gardenclub");
  }

  @Test
  void invalidInputGivesNoValue() throws Exception {
    ParksAndTrees.create(dir);
    change(
        "gml/dataset-description.json",
        "\"from\": \"pt:name\"",
        "\"from\": \"pt:name\", \"prefix\": \"x\"");
    for (RecordResult record : assess("gml").records()) {
      assertThat(record.status()).isEqualTo(ExecutionStatus.INCONCLUSIVE);
      assertThat(record.value()).isNull();
      assertThat(record.limitations()).containsExactly("DESCRIPTION_INVALID");
      assertThat(evidence(record))
          .contains("\"PREFIX_NOT_ALLOWED\"", "\"/objectTypes/0/properties/name/prefix\"");
    }
    Files.writeString(dir.resolve("geopackage/green.gpkg"), "no data");
    for (RecordResult record : assess("geopackage").records()) {
      assertThat(record.status()).isEqualTo(ExecutionStatus.INCONCLUSIVE);
      assertThat(record.limitations()).containsExactly("DATASET_UNREADABLE");
      assertThat(evidence(record)).contains("\"FORMAT_NOT_SUPPORTED\"");
    }
  }

  @Test
  void nothingToMeasureAndAWrongConfiguration() {
    ParksAndTrees.create(dir);
    Path folder = dir.resolve("geopackage");
    Snapshot snapshot = Snapshot.directory(folder, "dataset-description.json", "green.gpkg");
    write(folder, "{ \"file\": \"green.gpkg\", \"source\": \"tree_visit\" }");
    Assessment assessment =
        Assessment.of(snapshot, Statement.of(COMPLETENESS), Statement.of(UNIQUENESS));
    for (RecordResult record : harness.assess(assessment).records()) {
      assertThat(record.status()).isEqualTo(ExecutionStatus.INAPPLICABLE);
      assertThat(record.value()).isNull();
      assertThat(record.limitations()).containsExactly("NOTHING_TO_ASSESS");
    }
    String check = "https://open-fitness-framework.org/ofe/checks/identifier-completeness";
    RecordResult wrong =
        harness.assess(assessment.withCheckConfiguration(check, "{\"maxGroups\": 0}")).record(0);
    assertThat(wrong.status()).isEqualTo(ExecutionStatus.ERROR);
    assertThat(wrong.limitations()).containsExactly("CHECK_CONFIGURATION_INVALID");
  }

  private static void write(Path folder, String objectTypes) {
    try {
      Files.writeString(
          folder.resolve("dataset-description.json"),
          """
          { "format": "https://open-fitness-framework.org/formats/dataset-description/0.1",
            "title": "%1$s", "language": "en", "namespaces": { "t": "urn:t" },
            "objectTypes": [ %2$s ] }
          """
              .formatted(GeoPackages.MARKER, objectTypes),
          UTF_8);
    } catch (IOException e) {
      throw new java.io.UncheckedIOException(e);
    }
  }

  /** The marker is in every cell, in the GML file and in the prefixes. */
  @Test
  void noIdentifierGetsOutOfTheReleasedEngine() throws Exception {
    Path data = Files.createDirectory(dir.resolve("data"));
    Path evidence = Files.createDirectory(dir.resolve("evidence"));
    GeoPackages.marked(data.resolve("things.gpkg"), 5);
    String object = "<c:member><t:T gml:id='o%d'>%s</t:T></c:member>";
    String name = "<t:n>" + GeoPackages.MARKER + "</t:n>";
    Files.writeString(
        data.resolve("a.gml"),
        "<c:C xmlns:c='urn:c' xmlns:t='urn:t' xmlns:gml='http://www.opengis.net/gml/3.2'>"
            + object.formatted(1, name)
            + object.formatted(2, name)
            + object.formatted(3, "")
            + "</c:C>",
        UTF_8);
    String id =
        "{ \"type\": \"string\", \"x-ogc-role\": \"id\", \"prefix\": \""
            + GeoPackages.MARKER
            + "\" }";
    write(
        data,
        ("{ \"file\": \"things.gpkg\", \"source\": \"things\", \"additions\": { \"label\": %1$s,"
                + " \"height\": %1$s } }, { \"file\": \"a.gml\", \"source\": \"t:T\","
                + " \"additions\": { \"t:n\": %1$s } }")
            .formatted(id));
    CommandLine ofe =
        new CommandLine(
            Files.createDirectory(dir.resolve("ofe")),
            plugins -> Files.copy(JAR, plugins.resolve("plugin.jar")));

    CommandLine.Assessed assessed = ofe.assess(data, evidence, List.of(COMPLETENESS, UNIQUENESS));

    PluginJar jar = PluginJar.read(JAR);
    VerifiedReport report =
        ofe.reports()
            .verify(
                assessed.jws(),
                Stream.of(COMPLETENESS, UNIQUENESS)
                    .map(d -> {
                      String[] parts = d.id().split("/", -1);
                      String path = "definitions/" + parts[parts.length - 2] + "-0.1.json";
                      return DefinitionEntry.genericOnly(
                          d, Objects.requireNonNull(jar.bytes(path)));
                    })
                    .toList());
    List<AssertionRecord> records = report.credential().offReport().assertions();
    assertThat(Objects.requireNonNull(records.get(0).value()).value()).isEqualTo("0.875");
    assertThat(Objects.requireNonNull(records.get(1).value()).value()).isEqualTo("0");
    StringBuilder stored = new StringBuilder();
    try (Stream<Path> files = Files.walk(evidence)) {
      for (Path file : files.filter(Files::isRegularFile).toList()) {
        stored.append(Files.readString(file, UTF_8));
      }
    }
    assertThat(stored)
        .contains("\"NOT_UNIQUE_IN_DATASET\"", "\"NOT_UNIQUE_IN_TYPE\"", "\"IDENTIFIER_EMPTY\"");
    for (String text :
        List.of(
            stored.toString(),
            new String(report.payloadBytes(), UTF_8),
            assessed.exit().stdout(),
            assessed.exit().stderr())) {
      assertThat(text)
          .doesNotContainIgnoringCase(GeoPackages.MARKER)
          .doesNotContain(GeoPackages.MARKER_NUMBER);
    }
  }
}
