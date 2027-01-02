package org.openfitnessframework.off.checks.interoperability.e2e;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.openfitnessframework.off.checks.interoperability.e2e.CountryData.Decided;
import org.openfitnessframework.off.checks.interoperability.example.RoadExamples;
import org.openfitnessframework.off.checks.interoperability.example.TwoCountries;
import org.openfitnessframework.off.core.canon.Jcs;
import org.openfitnessframework.off.core.definition.DefinitionEntry;
import org.openfitnessframework.off.core.json.JsonArray;
import org.openfitnessframework.off.core.json.JsonNumber;
import org.openfitnessframework.off.core.json.JsonObject;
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
 * AC-13 to AC-15, AC-17). The same for both countries together, with one report for two decisions
 * (PROJ-14 AC-6 to AC-9, AC-11). The release gate runs this class with the files of the release.
 */
class DataToDecisionIT {

  /** How long an assessment may take (PROJ-9 AC-17, PROJ-14 AC-11). */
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
      jws = CountryData.published(name).assess(PublishedProfile.ROADS, ofe, null).jws();
      times.add(Duration.ofNanos(System.nanoTime() - start));
    }
    times.sort(null);
    System.out.println("PROJ-9 AC-17: " + name + " took " + times);
    assertThat(times.get(1)).isLessThanOrEqualTo(LIMIT);

    Decided decided = CountryData.decide(PublishedProfile.ROADS, ofe, jws, method, DEFINITIONS);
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
    CountryData.published("borea/1").assess(PublishedProfile.ROADS, ofe, evidence);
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

  /** Changes one thing in a copy of published data. */
  interface Change {
    void in(Path folder) throws Exception;
  }

  /**
   * A variant of published data.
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
            PublishedProfile.ROADS,
            ofe,
            new CountryData(folder).assess(PublishedProfile.ROADS, ofe, null).jws(),
            method,
            DEFINITIONS);
    assertThat(decided.decision().errors()).isEmpty();
    assertThat(decided.decision().result()).isEqualTo(DecisionResult.NOT_FIT);
    assertThat(missed(decided)).containsExactly(variant.misses());
  }

  /** Assesses a folder with both countries once. */
  private static String assessTogether(Path folder) throws IOException {
    return new CountryData(folder).assess(PublishedProfile.CROSS_BORDER_ROADS, ofe, null).jws();
  }

  private static Decided decide(PublishedProfile profile, String jws) {
    Decided decided = CountryData.decide(profile, ofe, jws, method, DEFINITIONS);
    assertThat(decided.decision().errors()).isEmpty();
    assertThat(decided.decision().requirementResults()).hasSize(4);
    return decided;
  }

  /** PROJ-14 AC-6, AC-7 and AC-11: both decisions come from one report. */
  @ParameterizedTest
  @CsvSource({
    "1, 1, 0.9, 0.9, NOT_FIT, crossings-connected classes-comparable",
    "2, 1, 1, 0.9, NOT_FIT, classes-comparable",
    "1, 2, 0.9, 1, NOT_FIT, crossings-connected",
    "2, 2, 1, 1, FIT, ''",
  })
  void bothCountriesGetTwoDecisionsFromOneReport(
      String auria,
      String borea,
      String connected,
      String comparable,
      DecisionResult roads,
      String missedByRoads)
      throws IOException {
    Path data = TwoCountries.together(work.resolve("data"), auria, borea);
    List<Duration> times = new ArrayList<>();
    String jws = "";
    for (int run = 0; run < 3; run++) {
      long start = System.nanoTime();
      jws = assessTogether(data);
      times.add(Duration.ofNanos(System.nanoTime() - start));
    }
    times.sort(null);
    System.out.println("PROJ-14 AC-11: Auria " + auria + " and Borea " + borea + " took " + times);
    assertThat(times.get(1)).isLessThanOrEqualTo(LIMIT);

    Decided decided = decide(PublishedProfile.CROSS_BORDER_ROADS, jws);
    assertThat(values(decided)).containsExactly("1", "1", connected, comparable);
    assertThat(decided.decision().result()).isEqualTo(roads);
    assertThat(String.join(" ", missed(decided))).isEqualTo(missedByRoads);

    Decided map = decide(PublishedProfile.OVERVIEW_MAP, jws);
    assertThat(map.decision().result()).isEqualTo(DecisionResult.FIT);
  }

  /** The evidence of all checks by the name of their definition. */
  private static Map<String, JsonValue> evidence(Path folder) throws IOException {
    Map<String, JsonValue> evidence = new HashMap<>();
    try (Stream<Path> files = Files.list(folder)) {
      // beside each file is a description of it, with the ending .json
      for (Path file : files.filter(f -> !f.toString().endsWith(".json")).toList()) {
        JsonValue content = OffJson.parse(Files.readAllBytes(file)).value();
        String definition = Reports.text(Reports.member(content, "definition"), "id");
        evidence.put(definition.replaceAll(".*/defs/(.*)/.*", "$1"), content);
      }
    }
    return evidence;
  }

  private static List<JsonValue> list(JsonValue object, String name) {
    return ((JsonArray) Reports.member(object, name)).elements();
  }

  /** The only occurrence of the only gap in a piece of evidence. */
  private static JsonValue onlyGap(JsonValue evidence, String code) {
    assertThat(list(evidence, "gaps")).hasSize(1);
    JsonValue group = list(evidence, "gaps").getFirst();
    assertThat(Reports.text(group, "code")).isEqualTo(code);
    assertThat(list(group, "occurrences")).hasSize(1);
    return list(group, "occurrences").getFirst();
  }

  private static String crossing(JsonValue gap) {
    return Reports.text(Reports.member(Reports.member(gap, "place"), "crossing"), "id");
  }

  /** The place of a road, as JSON without spaces. */
  private static String side(JsonValue gap, int number) {
    return new String(
        Jcs.write((JsonObject) Reports.member(list(gap, "sides").get(number), "place")).value(),
        UTF_8);
  }

  /** PROJ-14 AC-8: exactly two gaps; the crossings in order are only counted. */
  @Test
  void twoGapsAreLeftBetweenBothVersions1() throws Exception {
    Path folder = Files.createDirectories(work.resolve("evidence"));
    new CountryData(TwoCountries.together(work.resolve("data"), "1"))
        .assess(PublishedProfile.CROSS_BORDER_ROADS, ofe, folder);
    Map<String, JsonValue> evidence = evidence(folder);
    assertThat(evidence).hasSize(4);
    for (String name : List.of("common-reference-system", "combined-identifier-uniqueness")) {
      assertThat(list(Objects.requireNonNull(evidence.get(name)), "gaps")).as(name).isEmpty();
    }
    JsonValue connected = Objects.requireNonNull(evidence.get("connected-crossings"));
    JsonValue comparable = Objects.requireNonNull(evidence.get("comparable-crossing-classes"));
    for (JsonValue crossings : List.of(connected, comparable)) {
      assertThat(
              new String(
                  Jcs.write((JsonObject) Reports.member(crossings, "counts")).value(), UTF_8))
          .isEqualTo("{\"met\":9,\"notAssessable\":0,\"total\":10}");
    }

    JsonValue apart = onlyGap(connected, "TOO_FAR_APART");
    assertThat(crossing(apart)).isEqualTo("4");
    assertThat(list(apart, "sides")).hasSize(2);
    assertThat(side(apart, 0))
        .isEqualTo(
            "{\"file\":\"auria/auria-roads.gml\",\"folder\":\"auria\",\"object\":\""
                + TwoCountries.linkAt("auria", "1", 4)
                + "\",\"type\":\"tn-ro:RoadLink\"}");
    assertThat(side(apart, 1))
        .startsWith("{\"file\":\"borea/borea-roads.gpkg\",\"folder\":\"borea\",\"object\":")
        .endsWith(",\"type\":\"STR_ABS\"}");
    JsonValue distance = list(apart, "measured").getFirst();
    assertThat(Reports.text(distance, "name")).isEqualTo("distance");
    assertThat(((JsonNumber) Reports.member(distance, "value")).bigDecimalValue().doubleValue())
        .isBetween(14.9, 15.1);

    JsonValue unexplained = onlyGap(comparable, "CLASS_NOT_EXPLAINED");
    assertThat(crossing(unexplained)).isEqualTo("7");
    assertThat(Reports.text(unexplained, "codeInUse")).isEqualTo("99");
    assertThat(list(unexplained, "sides")).hasSize(1);
    assertThat(side(unexplained, 0)).contains("\"folder\":\"borea\"");
  }

  /** Changes the line of an Auria link in a folder with both countries. */
  private static Change line(String link, UnaryOperator<String> change) {
    return folder -> {
      Path gml = folder.resolve("auria/auria-roads.gml");
      String text = Files.readString(gml, UTF_8);
      int start = text.indexOf("<gml:posList>", text.indexOf("gml:id=\"" + link + "\"")) + 13;
      int end = text.indexOf("</gml:posList>", start);
      Files.writeString(
          gml,
          text.substring(0, start) + change.apply(text.substring(start, end)) + text.substring(end),
          UTF_8);
    };
  }

  private static String axesSwapped(String positions) {
    return positions.replaceAll("(\\S+) (\\S+)", "$2 $1");
  }

  /** Moves the first or last position by 6 m; one degree of latitude is 111.34 km here. */
  private static String endMoved(String positions, boolean first) {
    String[] numbers = positions.split(" ", -1);
    int latitude = first ? 0 : numbers.length - 2;
    numbers[latitude] =
        String.format(Locale.ROOT, "%.7f", Double.parseDouble(numbers[latitude]) + 6 / 111_340.0);
    return String.join(" ", numbers);
  }

  static Stream<Variant> variantsOfBoth() throws Exception {
    String inland = TwoCountries.linkInland("auria", "2");
    String atCrossing = TwoCountries.linkAt("auria", "2", 2);
    boolean begins = TwoCountries.beginsAt("auria", "2", 2);
    return Stream.of(
        new Variant("common-reference-system", line(inland, DataToDecisionIT::axesSwapped)),
        // the identifier that the description of Borea gives the section with the number 1
        new Variant(
            "identifiers-unique-together",
            folder -> {
              Path gml = folder.resolve("auria/auria-roads.gml");
              String text = Files.readString(gml, UTF_8);
              String id =
                  "<base:localId>%s</base:localId>\n          <base:namespace>%s</base:namespace>";
              String before = id.formatted(inland, "https://data.auria.example/roads");
              assertThat(text).containsOnlyOnce(before);
              Files.writeString(
                  gml,
                  text.replace(
                      before, id.formatted("1", "https://data.borea.example/road-section")),
                  UTF_8);
            }),
        new Variant("crossings-connected", line(atCrossing, line -> endMoved(line, begins))),
        new Variant(
            "classes-comparable",
            folder ->
                sql("UPDATE STR_ABS SET STR_KL = 7 WHERE ABS_NR = "
                        + TwoCountries.linkAt("borea", "2", 5))
                    .in(folder.resolve("borea"))));
  }

  /** PROJ-14 AC-9. */
  @ParameterizedTest
  @MethodSource("variantsOfBoth")
  void everyVariantOfBothMissesExactlyItsRequirement(Variant variant) throws Exception {
    Path folder = TwoCountries.together(work.resolve("data"), "2");
    variant.change().in(folder);
    Decided decided = decide(PublishedProfile.CROSS_BORDER_ROADS, assessTogether(folder));
    assertThat(decided.decision().result()).isEqualTo(DecisionResult.NOT_FIT);
    assertThat(missed(decided)).containsExactly(variant.misses());
  }

  /** PROJ-14 EC-1: one country only. */
  @ParameterizedTest
  @ValueSource(strings = {"auria", "borea"})
  void oneCountryAloneIsNotEnough(String country) throws IOException {
    Path folder = work.resolve("data");
    TwoCountries.copy(country, "2", folder.resolve(country));
    String jws = assessTogether(folder);
    for (PublishedProfile profile :
        List.of(PublishedProfile.CROSS_BORDER_ROADS, PublishedProfile.OVERVIEW_MAP)) {
      Decided decided = decide(profile, jws);
      assertThat(decided.decision().result()).isNotEqualTo(DecisionResult.FIT);
      List<AssertionRecord> records = decided.report().credential().offReport().assertions();
      assertThat(Objects.requireNonNull(records.getFirst().value()).value()).isEqualTo("1");
      assertThat(records.subList(1, 4)).allMatch(record -> record.value() == null);
      assertThat(records.subList(1, 4).stream().flatMap(record -> record.limitations().stream()))
          .containsExactly("SECOND_DATASET_MISSING", "TWO_NETWORKS_NEEDED", "TWO_NETWORKS_NEEDED");
    }
  }

  /** PROJ-14 EC-2: two other networks, far from every crossing of the list. */
  @Test
  void otherDataHasNoRoadAtAnyCrossing() throws IOException {
    Path data = work.resolve("data");
    for (String version : List.of("4.0", "5.0")) {
      Path folder = Files.createDirectories(data.resolve("gml-" + version + "/models"));
      for (Path model : InspireRoads.MODELS) {
        Files.copy(model, folder.resolve(model.getFileName()));
      }
      for (Path file :
          List.of(
              Path.of("descriptions/inspire-roads/gml-" + version + "/dataset-description.json"),
              Path.of("examples/inspire-roads/gml-" + version + "/roads.gml"))) {
        Files.copy(RoadExamples.ARTIFACTS.resolve(file), folder.resolveSibling(file.getFileName()));
      }
    }
    Path folder = Files.createDirectories(work.resolve("evidence"));
    new CountryData(data).assess(PublishedProfile.CROSS_BORDER_ROADS, ofe, folder);
    List<JsonValue> groups =
        list(Objects.requireNonNull(evidence(folder).get("connected-crossings")), "gaps");
    assertThat(groups).allMatch(group -> Reports.text(group, "code").equals("ROAD_MISSING"));
    assertThat(groups.stream().flatMap(group -> list(group, "occurrences").stream())).hasSize(10);
  }

  /** PROJ-14 EC-3: other names, and the other country first. */
  @Test
  void theNamesOfTheFoldersDoNotMatter() throws IOException {
    Path data = work.resolve("data");
    TwoCountries.copy("auria", "1", data.resolve("south of the sea"));
    TwoCountries.copy("borea", "1", data.resolve("north"));
    String jws = assessTogether(data);
    Decided decided = decide(PublishedProfile.CROSS_BORDER_ROADS, jws);
    assertThat(values(decided)).containsExactly("1", "1", "0.9", "0.9");
    assertThat(decided.decision().result()).isEqualTo(DecisionResult.NOT_FIT);
    assertThat(decide(PublishedProfile.OVERVIEW_MAP, jws).decision().result())
        .isEqualTo(DecisionResult.FIT);
  }
}
