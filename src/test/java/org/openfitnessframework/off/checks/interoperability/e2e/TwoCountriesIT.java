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
 * Auria and Borea in one dataset version: the seven checks of release 0.1 and the two that look at
 * several datasets, from the packaged JAR through the engine (PROJ-11 AC-1, AC-2, AC-10, AC-15).
 */
class TwoCountriesIT {

  /** 14 of 15: Auria explains all 10 of its codes, Borea 4 of 5. */
  private static final String CODES_OF_VERSION_1 = "0.933333333333";

  private static final Pattern FILE = Pattern.compile("\"file\":\"([^\"]*)\"");

  private static EngineHarness harness;
  private static final List<Artifact> MODELS = new ArrayList<>();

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
    List<ArtifactRef> definitions =
        PinnedDefinitions.MAIN.stream().sorted(Comparator.comparing(ArtifactRef::id)).toList();
    Statement[] statements =
        definitions.stream()
            .map(d ->
                name(d).startsWith("mandatory") ? Statement.of(d, parameters) : Statement.of(d))
            .toArray(Statement[]::new);
    List<RecordResult> records =
        harness
            .assess(
                Assessment.of(Snapshot.directory(folder, files(folder)), statements)
                    .withArtifacts(MODELS.toArray(Artifact[]::new)))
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

    assertThat(both).hasSize(9);
    for (Map.Entry<String, RecordResult> e : both.entrySet()) {
      String name = e.getKey();
      Map<String, Long> details = details(e.getValue());
      if (name.equals("combined-identifier-uniqueness")) {
        assertThat(details.get("uniqueAcrossDatasets"))
            .isEqualTo(details.get("mainIdentifiers"))
            .isEqualTo(details(both, "identifier-uniqueness").get("mainIdentifiers"));
        assertThat(Objects.requireNonNull(auria.get(name)).limitations())
            .containsExactly("SECOND_DATASET_MISSING");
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
      boolean hasGap = version.equals("1") && name.equals("code-documentation");
      assertThat(value(e.getValue())).as(name).isEqualTo(hasGap ? CODES_OF_VERSION_1 : "1");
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
