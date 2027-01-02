package org.openfitnessframework.off.checks.interoperability.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.openfitnessframework.off.checks.interoperability.example.RoadExamples;
import org.openfitnessframework.off.checks.interoperability.example.TwoCountries;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness.Artifact;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness.Assessment;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness.RecordResult;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness.Snapshot;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness.Statement;
import org.openfitnessframework.off.checks.interoperability.plugin.PinnedDefinitions;
import org.openfitnessframework.off.core.json.JsonString;
import org.openfitnessframework.off.core.model.ArtifactRef;
import org.openfitnessframework.off.core.model.ExecutionStatus;

/**
 * Auria and Borea in one dataset version: the seven checks of release 0.1 and the four that look at
 * several datasets, from the packaged JAR through the engine (PROJ-11 AC-1, AC-2, AC-10, AC-15,
 * PROJ-12 AC-15, PROJ-13 AC-11).
 */
class TwoCountriesIT {

  /**
   * The values of version 1 that are not 1. Codes: 14 of 15, because Auria explains all 10 of its
   * codes, Borea 4 of 5. Crossings: 9 of 10, at 4 the ends are too far apart, at 7 the class of
   * Borea is not explained.
   */
  private static final Map<String, String> VERSION_1 =
      Map.of(
          "code-documentation",
          "0.933333333333",
          "connected-crossings",
          "0.9",
          "comparable-crossing-classes",
          "0.9");

  private static final Pattern FILE = Pattern.compile("\"file\":\"([^\"]*)\"");

  private static EngineHarness harness;
  private static final List<Artifact> MODELS = new ArrayList<>();
  private static final List<Artifact> PINNED = new ArrayList<>();

  @TempDir Path dir;

  @BeforeAll
  static void load() throws IOException {
    harness = EngineHarness.forPackagedJar();
    for (Path model : InspireRoads.MODELS) {
      MODELS.add(
          new Artifact(
              "https://open-fitness-framework.org/models/road-core/0.1/" + model.getFileName(),
              Files.readAllBytes(model)));
    }
    PINNED.addAll(MODELS);
    PINNED.add(new Artifact(RoadExamples.CROSSINGS_ID, Files.readAllBytes(RoadExamples.CROSSINGS)));
  }

  @AfterAll
  static void close() {
    harness.close();
  }

  private static String name(ArtifactRef definition) {
    return definition.id().replaceAll(".*/defs/(.*)/.*", "$1");
  }

  /** The record of every check of the plug-in by its name. */
  private static Map<String, RecordResult> assess(Path folder) throws IOException {
    String parameters =
        MODELS.stream()
            .map(Artifact::refJson)
            .collect(Collectors.joining(", ", "{\"models\": [", "]}"));
    Artifact links =
        MODELS.stream().filter(m -> m.refJson().contains("road-link")).findFirst().orElseThrow();
    String crossings =
        "{\"crossings\": %s, \"links\": %s, \"searchRadiusMetres\": 50, "
            .formatted(PINNED.getLast().refJson(), links.refJson());
    String classes =
        crossings
            + "\"codeList\": \"http://inspire.ec.europa.eu/codelist/FunctionalRoadClassValue\"}";
    List<ArtifactRef> definitions =
        PinnedDefinitions.MAIN.stream().sorted(Comparator.comparing(ArtifactRef::id)).toList();
    Statement[] statements =
        definitions.stream()
            .map(d ->
                switch (name(d)) {
                  case "mandatory-element-completeness" -> Statement.of(d, parameters);
                  case "connected-crossings" ->
                      Statement.of(d, crossings + "\"toleranceMetres\": 5}");
                  case "comparable-crossing-classes" -> Statement.of(d, classes);
                  default -> Statement.of(d);
                })
            .toArray(Statement[]::new);
    List<RecordResult> records =
        harness
            .assess(
                Assessment.of(Snapshot.directory(folder, files(folder)), statements)
                    .withArtifacts(PINNED.toArray(Artifact[]::new)))
            .records();
    Map<String, RecordResult> byName = new LinkedHashMap<>();
    for (int i = 0; i < records.size(); i++) {
      byName.put(name(definitions.get(i)), records.get(i));
    }
    return byName;
  }

  private static String[] files(Path folder) throws IOException {
    try (Stream<Path> files = Files.walk(folder)) {
      return files
          .filter(Files::isRegularFile)
          .map(f -> folder.relativize(f).toString().replace('\\', '/'))
          .sorted()
          .toArray(String[]::new);
    }
  }

  private static Map<String, Long> details(RecordResult record) {
    Map<String, Long> numbers = new TreeMap<>();
    Objects.requireNonNull(record.details())
        .members()
        .forEach((name, v) -> numbers.put(name, Long.parseLong(((JsonString) v).value())));
    return numbers;
  }

  private static String value(RecordResult record) {
    assertThat(record.status()).isEqualTo(ExecutionStatus.COMPLETED);
    return Objects.requireNonNull(record.value()).value();
  }

  @ParameterizedTest
  @ValueSource(strings = {"1", "2"})
  void everyCheckMeasuresBothTogether(String version) throws IOException {
    Map<String, RecordResult> auria = assess(TwoCountries.published("auria", version));
    Map<String, RecordResult> borea = assess(TwoCountries.published("borea", version));
    Map<String, RecordResult> both = assess(TwoCountries.together(dir, version));

    assertThat(both).hasSize(11);
    for (Map.Entry<String, RecordResult> e : both.entrySet()) {
      String name = e.getKey();
      Map<String, Long> details = details(e.getValue());
      if (name.equals("combined-identifier-uniqueness")) {
        assertThat(details.get("uniqueAcrossDatasets"))
            .isEqualTo(details.get("mainIdentifiers"))
            .isEqualTo(details(both, "identifier-uniqueness").get("mainIdentifiers"));
        assertThat(Objects.requireNonNull(auria.get(name)).limitations())
            .containsExactly("SECOND_DATASET_MISSING");
      } else if (name.equals("connected-crossings")) {
        assertThat(details)
            .isEqualTo(
                Map.of("connectedCrossings", version.equals("1") ? 9L : 10L, "crossings", 10L));
        assertThat(Objects.requireNonNull(auria.get(name)).limitations())
            .containsExactly("TWO_NETWORKS_NEEDED");
      } else if (name.equals("comparable-crossing-classes")) {
        long comparable = version.equals("1") ? 9L : 10L;
        assertThat(details)
            .isEqualTo(
                Map.of(
                    "comparableCrossings",
                    comparable,
                    "crossings",
                    10L,
                    "equalClassCrossings",
                    comparable));
        assertThat(Objects.requireNonNull(borea.get(name)).limitations())
            .containsExactly("TWO_NETWORKS_NEEDED");
      } else {
        // every definition counts all datasets together
        Map<String, Long> sum = details(auria, name);
        details(borea, name).forEach((n, number) -> sum.merge(n, number, Long::sum));
        if (name.equals("mandatory-element-completeness")) {
          // except the properties of the models, which are the same for both
          sum.putAll(Map.of("mandatoryElements", 7L, "completeElements", 7L));
        }
        assertThat(details).as(name).isEqualTo(sum);
      }
      String expected = version.equals("1") ? VERSION_1.getOrDefault(name, "1") : "1";
      boolean hasGap = !expected.equals("1");
      assertThat(value(e.getValue())).as(name).isEqualTo(expected);
      String evidence = evidence(e.getValue());
      assertThat(evidence.contains("\"gaps\":[]")).as(name).isEqualTo(!hasGap);
      assertThat(FILE.matcher(evidence).results().map(m -> m.group(1)))
          .as(name)
          .allMatch(file -> file.startsWith("auria/") || file.startsWith("borea/"));
    }
    if (version.equals("1")) {
      assertThat(evidence(Objects.requireNonNull(both.get("code-documentation"))))
          .contains("\"file\":\"borea/borea-roads.gpkg\"", "\"codeInUse\":\"99\"");
    }
  }

  private static String evidence(RecordResult record) {
    return record.evidence().getFirst().text().replaceAll("\\s", "");
  }

  private static Map<String, Long> details(Map<String, RecordResult> records, String name) {
    return details(Objects.requireNonNull(records.get(name)));
  }
}
