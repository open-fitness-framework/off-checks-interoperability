package org.openfitnessframework.off.checks.interoperability.e2e;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.openfitnessframework.off.checks.interoperability.e2e.CountryData.Decided;
import org.openfitnessframework.off.core.definition.DefinitionEntry;
import org.openfitnessframework.off.core.json.JsonValue;
import org.openfitnessframework.off.core.json.OffJson;
import org.openfitnessframework.off.core.model.ArtifactRef;
import org.openfitnessframework.off.core.model.AssertionRecord;
import org.openfitnessframework.off.core.model.DecisionResult;
import org.openfitnessframework.off.core.model.RequirementOutcome;
import org.openfitnessframework.off.core.model.RequirementResult;

/**
 * The example countries from data to decision: the released engine on the command line with the
 * packaged plug-in and the profile, its signed report verified and evaluated with off-core (PROJ-9
 * AC-13 to AC-15, AC-17).
 */
class DataToDecisionIT {

  /** AC-17: how long an assessment may take. */
  private static final Duration LIMIT = Duration.ofSeconds(30);

  private static final Path JAR = Path.of(Ofe.property("plugin.jar"));
  private static final List<DefinitionEntry> DEFINITIONS = CountryData.definitions(JAR);

  @TempDir static Path shared;

  private static CommandLine ofe;
  private static ArtifactRef method;

  @TempDir Path work;

  @BeforeAll
  static void install() throws IOException {
    ofe = new CommandLine(Files.createDirectories(shared.resolve("ofe")), JAR);
    method = ofe.method();
  }

  private static List<String> missed(Decided decided) {
    return decided.decision().requirementResults().stream()
        .filter(r -> r.outcome() != RequirementOutcome.PASS)
        .map(RequirementResult::id)
        .toList();
  }

  private static List<String> values(Decided decided) {
    return decided.report().credential().offReport().assertions().stream()
        .map(r -> Objects.requireNonNull(r.value()).value())
        .toList();
  }

  @ParameterizedTest
  @CsvSource({
    "auria/1, FIT, 1",
    "auria/2, FIT, 1",
    "borea/1, NOT_FIT, 0.8",
    "borea/2, FIT, 1",
  })
  void everyDatasetGetsItsDecisionInTime(String name, DecisionResult result, String codes)
      throws IOException {
    List<Duration> times = new ArrayList<>();
    String jws = "";
    for (int run = 0; run < 3; run++) {
      long start = System.nanoTime();
      jws = CountryData.published(name).assess(ofe, null).jws();
      times.add(Duration.ofNanos(System.nanoTime() - start));
    }
    times.sort(null);
    System.out.println("PROJ-9 AC-17: " + name + " took " + times);
    assertThat(times.get(1)).isLessThanOrEqualTo(LIMIT);

    Decided decided = CountryData.decide(ofe, jws, method, DEFINITIONS);
    assertThat(decided.decision().errors()).isEmpty();
    assertThat(decided.decision().result()).isEqualTo(result);
    assertThat(decided.decision().requirementResults()).hasSize(6);
    assertThat(missed(decided))
        .isEqualTo(result == DecisionResult.FIT ? List.of() : List.of("codes-documented"));
    assertThat(values(decided)).containsExactly("1", "1", "1", "1", codes, "1");
    AssertionRecord record = decided.report().credential().offReport().assertions().get(4);
    if (name.equals("borea/1")) {
      JsonValue details = Objects.requireNonNull(record.details());
      assertThat(Reports.text(details, "explainedCodes")).isEqualTo("4");
      assertThat(Reports.text(details, "codes")).isEqualTo("5");
    }
  }

  /** AC-14: one gap in all the evidence, and it says what to explain. */
  @Test
  void theOnlyGapOfBoreaIsTheClass99() throws IOException {
    Path evidence = Files.createDirectories(work.resolve("evidence"));
    CountryData.published("borea/1").assess(ofe, evidence);
    List<String> gaps = new ArrayList<>();
    try (Stream<Path> files = Files.list(evidence)) {
      for (Path file : files.filter(f -> !f.toString().endsWith(".json")).toList()) {
        JsonValue content = OffJson.parse(Files.readAllBytes(file)).value();
        String text = Reports.member(content, "gaps").toString();
        if (Files.readString(file, UTF_8).contains("\"gaps\": [\n")) {
          gaps.add(Files.readString(file, UTF_8).replaceAll("\\s", ""));
        } else {
          assertThat(text).doesNotContain("code");
        }
      }
    }
    assertThat(gaps).hasSize(1);
    assertThat(gaps.getFirst())
        .containsOnlyOnce("\"codeInUse\"")
        .contains(
            "\"counts\":{\"total\":5,\"met\":4,\"notAssessable\":0}",
            "\"code\":\"CODE_NOT_EXPLAINED\"",
            "\"type\":\"STR_ABS\",\"property\":\"STR_KL\"",
            "\"codeInUse\":\"99\",\"measured\":[{\"name\":\"objects\",\"value\":24,");
  }

  /** Changes one thing in a copy of Borea 2. */
  interface Change {
    void in(Path folder) throws IOException, SQLException;
  }

  /**
   * A variant of Borea 2.
   *
   * @param misses the only requirement it misses
   * @param change what is different
   */
  record Variant(String misses, Change change) {

    @Override
    public String toString() {
      return misses;
    }
  }

  private static Change sql(String... statements) {
    return folder -> {
      try (Connection connection =
              DriverManager.getConnection("jdbc:sqlite:" + folder.resolve("borea-roads.gpkg"));
          Statement statement = connection.createStatement()) {
        for (String sql : statements) {
          assertThat(statement.executeUpdate(sql)).as(sql).isLessThanOrEqualTo(1);
        }
      }
    };
  }

  private static void describe(Path folder, String place, String text) throws IOException {
    Path file = folder.resolve("dataset-description.json");
    String before = Files.readString(file, UTF_8);
    String after = before.replace(place, text);
    assertThat(after).isNotEqualTo(before);
    Files.writeString(file, after, UTF_8);
  }

  static Stream<Variant> variants() {
    return Stream.of(
        new Variant(
            "identifiers-complete",
            folder -> {
              sql(
                      "CREATE TABLE STR_SCH (FID INTEGER PRIMARY KEY, GEOM POINT)",
                      "INSERT INTO gpkg_contents (table_name, data_type, identifier, last_change,"
                          + " srs_id) VALUES ('STR_SCH', 'features', 'signs',"
                          + " '2026-11-02T00:00:00.000Z', 25832)",
                      "INSERT INTO gpkg_geometry_columns VALUES ('STR_SCH', 'GEOM', 'POINT', 25832,"
                          + " 0, 0)",
                      "INSERT INTO STR_SCH SELECT 1, GEOM FROM STR_KNO WHERE FID = 1")
                  .in(folder);
              describe(
                  folder,
                  "\"objectTypes\": [",
                  """
                  "objectTypes": [
                    { "file": "borea-roads.gpkg", "source": "STR_SCH", "title": "Road sign",
                      "description": "A sign beside the road.",
                      "additions": {
                        "FID": { "title": "Technical key",
                          "description": "Tells the rows of this table apart.", "type": "string" },
                        "GEOM": { "title": "Position", "description": "Where the sign stands.",
                          "format": "geometry-point" } } },
                  """);
            }),
        new Variant("identifiers-unique", sql("UPDATE STR_ABS SET ABS_NR = 1 WHERE ABS_NR = 2")),
        // bytes 5 to 8 of a geometry name its reference system: 25833 instead of 25832
        new Variant(
            "spatial-reference",
            sql(
                "UPDATE STR_KNO SET GEOM = CAST(substr(GEOM, 1, 4) || x'E9640000' ||"
                    + " substr(GEOM, 9) AS BLOB) WHERE FID = 1")),
        new Variant("key-elements-documented", sql("ALTER TABLE STR_ABS ADD COLUMN LAERM DOUBLE")),
        new Variant("codes-documented", sql("UPDATE STR_ABS SET STR_KL = 7 WHERE ABS_NR = 1")),
        new Variant(
            "mandatory-elements", sql("UPDATE STR_ABS SET KN_VON = NULL WHERE ABS_NR = 1")));
  }

  @ParameterizedTest
  @MethodSource("variants")
  void everyVariantMissesExactlyItsRequirement(Variant variant) throws Exception {
    CountryData original = CountryData.published("borea/2");
    Path folder = work.resolve("variant");
    for (String file : original.files()) {
      Files.createDirectories(folder.resolve(file).getParent());
      Files.copy(original.folder().resolve(file), folder.resolve(file));
    }
    variant.change().in(folder);
    Decided decided =
        CountryData.decide(
            ofe, new CountryData(folder).assess(ofe, null).jws(), method, DEFINITIONS);
    assertThat(decided.decision().errors()).isEmpty();
    assertThat(decided.decision().result()).isEqualTo(DecisionResult.NOT_FIT);
    assertThat(missed(decided)).containsExactly(variant.misses());
  }
}
