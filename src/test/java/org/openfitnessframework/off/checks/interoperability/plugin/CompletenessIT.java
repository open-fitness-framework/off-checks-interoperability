package org.openfitnessframework.off.checks.interoperability.plugin;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.openfitnessframework.off.checks.interoperability.e2e.GeoPackages;
import org.openfitnessframework.off.checks.interoperability.e2e.InspireRoads;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness.Artifact;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness.Assessment;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness.RecordResult;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness.Snapshot;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness.Statement;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.OffJson;
import org.openfitnessframework.off.core.model.ArtifactRef;
import org.openfitnessframework.off.core.model.ExecutionStatus;

/** The check of mandatory values in the packaged JAR, through the real engine (PROJ-23). */
class CompletenessIT {

  private static final ArtifactRef CHECK =
      PinnedDefinitions.named("mandatory-element-completeness");

  /** A national model: other names, other codes, the class in a column of the road itself. */
  private static final String NATIONAL =
      """
      { "format": "https://open-fitness-framework.org/formats/dataset-description/0.1",
        "title": "National roads", "language": "en", "objectTypes": [
          { "file": "roads.gpkg", "source": "STRASSE", "model": "models/road-link.json",
            "properties": {
              "id": { "from": "NR" }, "geometry": { "from": "GEOM" },
              "startNode": { "from": "VON" }, "endNode": { "from": "NACH" },
              "functionalRoadClass": { "from": "KLASSE",
                "codes": { "A": "mainRoad", "B": "firstClass" } } } },
          { "file": "roads.gpkg", "source": "KNOTEN", "model": "models/road-node.json",
            "properties": { "id": { "from": "NR" }, "geometry": { "from": "GEOM" } } } ] }
      """;

  private static EngineHarness harness;
  private static Artifact[] models;
  private static String parameters;

  @TempDir Path dir;

  @BeforeAll
  static void load() throws IOException {
    harness = EngineHarness.forPackagedJar();
    List<Artifact> artifacts = new ArrayList<>();
    for (Path model : InspireRoads.MODELS) {
      artifacts.add(
          new Artifact(
              "https://open-fitness-framework.org/models/road-core/0.1/" + model.getFileName(),
              Files.readAllBytes(model)));
    }
    models = artifacts.toArray(Artifact[]::new);
    parameters = parameters(models);
  }

  @AfterAll
  static void close() {
    harness.close();
  }

  private static String parameters(Artifact... artifacts) {
    return Stream.of(artifacts)
        .map(Artifact::refJson)
        .collect(Collectors.joining(", ", "{\"models\": [", "]}"));
  }

  private static RecordResult assess(Path folder, String... files) {
    return harness
        .assess(
            Assessment.of(Snapshot.directory(folder, files), Statement.of(CHECK, parameters))
                .withArtifacts(models))
        .record(0);
  }

  private static String value(RecordResult record) {
    return Objects.requireNonNull(record.value()).value();
  }

  private static JsonObject details(int present, int mandatory, int complete) {
    String text =
        """
        {"presentValues": "%d", "mandatoryValues": "%d", "completeElements": "%d",
         "mandatoryElements": "7"}
        """
            .formatted(present, mandatory, complete);
    return (JsonObject) OffJson.parse(text.getBytes(UTF_8)).value();
  }

  private static String evidence(RecordResult record) {
    return record.evidence().getFirst().text().replaceAll("\\s", "");
  }

  /** Two tables of the national model, which {@link #NATIONAL} describes. */
  private String[] national(Object[][] roads, int nodes) throws IOException {
    InspireRoads.models(dir);
    Files.writeString(dir.resolve("dataset-description.json"), NATIONAL);
    Path file = dir.resolve("roads.gpkg");
    GeoPackages.table(file, "STRASSE", List.of("NR", "GEOM", "VON", "NACH", "KLASSE"), roads);
    Object[][] points = new Object[nodes][];
    for (int i = 0; i < nodes; i++) {
      points[i] = new Object[] {"k" + i, geometry(1)};
    }
    GeoPackages.table(file, "KNOTEN", List.of("NR", "GEOM"), points);
    return new String[] {
      "dataset-description.json", "models/road-link.json", "models/road-node.json", "roads.gpkg"
    };
  }

  private static Object[] road(int number, int from, int to, @Nullable String roadClass) {
    return new Object[] {"r" + number, geometry(2), "k" + from, "k" + to, roadClass};
  }

  /** The header of a geometry without an envelope, and its type. */
  private static byte[] geometry(int type) {
    return new byte[] {'G', 'P', 0, 1, 0, 0, 0, 0, 1, (byte) type, 0, 0, 0};
  }

  @ParameterizedTest
  @ValueSource(strings = {"4.0", "5.0"})
  void theInspireTestDataIsCompleteAndExplained(String version) {
    InspireRoads.create(dir, version);
    List<RecordResult> records =
        harness
            .assess(
                Assessment.of(
                        Snapshot.directory(dir, InspireRoads.FILES.toArray(String[]::new)),
                        Statement.of(CHECK, parameters),
                        Statement.of(PinnedDefinitions.named("key-element-documentation")),
                        Statement.of(PinnedDefinitions.named("element-documentation")),
                        Statement.of(PinnedDefinitions.named("code-documentation")))
                    .withArtifacts(models))
            .records();
    assertThat(records).hasSize(4).allSatisfy(r -> assertThat(value(r)).isEqualTo("1"));
    assertThat(records.getFirst().details()).isEqualTo(details(33, 33, 7));
  }

  @Test
  void aNationalGeoPackageGivesTheSameResultAsInspireGml() throws IOException {
    Path inspire = InspireRoads.create(Files.createDirectory(dir.resolve("inspire")), "4.0");
    Path data = inspire.resolve("roads.gml");
    String gml = Files.readString(data);
    String toLast =
        """
              <net:networkRef>
                <net:NetworkReference>
                  <net:element xlink:href="#L5"/>
                </net:NetworkReference>
              </net:networkRef>
        """;
    assertThat(gml).contains(toLast);
    // the last road has no class
    Files.writeString(data, gml.replaceFirst(java.util.regex.Pattern.quote(toLast), ""));
    RecordResult first = assess(inspire, InspireRoads.FILES.toArray(String[]::new));

    String[] files =
        national(
            new Object[][] {
              road(1, 0, 1, "A"),
              road(2, 1, 3, "A"),
              road(3, 1, 2, "B"),
              road(4, 0, 2, "B"),
              road(5, 2, 3, null)
            },
            4);
    RecordResult second = assess(dir, files);

    for (RecordResult record : List.of(first, second)) {
      assertThat(value(record)).isEqualTo("0.969696969696");
      assertThat(record.details()).isEqualTo(details(32, 33, 6));
      assertThat(evidence(record))
          .contains("\"code\":\"VALUE_MISSING\"", "\"total\":33,\"met\":32");
    }
    assertThat(evidence(first)).contains("\"property\":\"functionalRoadClass\",\"object\":\"L5\"");
    assertThat(evidence(second)).contains("\"property\":\"functionalRoadClass\",\"object\":5");
  }

  @Test
  void theExampleOfTheSpecification() throws IOException {
    Object[][] roads = new Object[1000][];
    for (int i = 0; i < roads.length; i++) {
      // 30 of them have no class
      roads[i] = road(i, i % 800, (i + 1) % 800, i % 33 == 1 && i < 990 ? null : "A");
    }

    RecordResult record = assess(dir, national(roads, 800));

    assertThat(value(record)).isEqualTo("0.995454545454");
    assertThat(record.details()).isEqualTo(details(6570, 6600, 6));
    assertThat(evidence(record))
        .contains("\"counts\":{\"total\":6600,\"met\":6570,\"notAssessable\":0}")
        .contains("\"count\":30,\"occurrences\":[")
        .containsOnlyOnce("\"code\":");
    assertThat(evidence(record).split("\"object\":", -1)).hasSize(31);
  }

  @Test
  void invalidInputGivesNoValue() throws IOException {
    String[] files = national(new Object[][] {road(1, 0, 1, "A")}, 1);
    Files.writeString(dir.resolve("roads.gpkg"), "no database");
    RecordResult unreadable = assess(dir, files);
    Files.writeString(dir.resolve("dataset-description.json"), "{}");
    RecordResult invalid = assess(dir, files);
    RecordResult unusable =
        harness
            .assess(
                Assessment.of(
                        Snapshot.directory(dir, files),
                        Statement.of(
                            CHECK, parameters(Artifact.text("https://example.org/m", "{}"))))
                    .withArtifacts(Artifact.text("https://example.org/m", "{}")))
            .record(0);

    assertThat(List.of(unreadable, invalid, unusable))
        .allSatisfy(r -> {
          assertThat(r.status()).isEqualTo(ExecutionStatus.INCONCLUSIVE);
          assertThat(r.value()).isNull();
          assertThat(r.evidence()).hasSize(1);
        })
        .extracting(RecordResult::limitations)
        .containsExactly(
            List.of("DATASET_UNREADABLE"),
            List.of("DESCRIPTION_INVALID"),
            List.of("MODEL_UNUSABLE"));
  }

  @Test
  void theDefinitionLimitsItsParameter() {
    String one = models[0].refJson();
    for (String wrong :
        List.of(
            "{}",
            "{\"models\": []}",
            "{\"models\": [" + one + ", " + one + "]}",
            "{\"models\": [" + one + "], \"more\": 1}",
            "{\"models\": [{\"id\": \"https://example.org/m\"}]}",
            parameters(
                Stream.iterate(0, i -> i + 1)
                    .limit(21)
                    .map(i -> Artifact.text("https://example.org/" + i, "{}"))
                    .toArray(Artifact[]::new)))) {
      assertThat(isRefused(wrong)).as(wrong).isTrue();
    }
  }

  /** The engine refuses the order, or the record has no value because of its parameters. */
  private boolean isRefused(String wrong) {
    try {
      RecordResult record =
          harness
              .assess(
                  Assessment.of(Snapshot.text("a.txt", "a"), Statement.of(CHECK, wrong))
                      .withArtifacts(models))
              .record(0);
      return record.value() == null
          && record.limitations().stream().anyMatch(l -> l.contains("PARAMETER"));
    } catch (AssertionError e) {
      return String.valueOf(e.getMessage()).contains("refuses the order");
    }
  }

  /** Words of one data model stand nowhere in the JAR; NOTICE names sources of this repository. */
  @Test
  void theJarNamesNoRoadsAndNoInspire() {
    PluginJar jar = PluginJar.read(Path.of(System.getProperty("plugin.jar")));
    assertThat(jar.names())
        .noneMatch(n -> n.toLowerCase(Locale.ROOT).matches(".*(road|inspire|transport).*"));
    for (String name : jar.names()) {
      byte[] bytes = jar.bytes(name);
      if (bytes == null || name.endsWith("/") || name.matches("META-INF/(NOTICE|LICENSE).*")) {
        continue;
      }
      assertThat(new String(bytes, java.nio.charset.StandardCharsets.ISO_8859_1))
          .as(name)
          .doesNotContainIgnoringCase("inspire")
          .doesNotContainPattern("(?i)\\broads?\\b|road-|RoadLink");
    }
  }
}
