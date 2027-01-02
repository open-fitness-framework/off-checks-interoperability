package org.openfitnessframework.off.checks.interoperability.e2e;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.openfitnessframework.off.checks.interoperability.example.RoadExamples;
import org.openfitnessframework.off.checks.interoperability.example.TwoCountries;
import org.openfitnessframework.off.checks.interoperability.plugin.PinnedDefinitions;
import org.openfitnessframework.off.checks.interoperability.plugin.PluginJar;
import org.openfitnessframework.off.core.canon.Digests;
import org.openfitnessframework.off.core.definition.DefinitionEntry;
import org.openfitnessframework.off.core.jose.VerifiedReport;
import org.openfitnessframework.off.core.model.ArtifactRef;

/**
 * The checks of crossings with the released {@code ofe} JAR and the published artifact directory:
 * no name of a node, coordinate or other value of the data is in any evidence, report or log
 * (PROJ-12 AC-12), except codes that have no shared meaning, only in the evidence (PROJ-13 AC-8).
 */
class CrossingsCommandLineIT {

  private static final String MARKER = GeoPackages.MARKER;
  private static final Pattern POSITION = Pattern.compile("\\d+\\.\\d{7}");

  /** Changes the data without classes of the plug-in, which are only in its JAR here. */
  private static void change(Path file, String... sql) throws Exception {
    try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + file);
        Statement statement = connection.createStatement()) {
      for (String change : sql) {
        assertThat(statement.executeUpdate(change)).as(change).isPositive();
      }
    }
  }

  @Test
  void onlyPositionsOfTheListGetOut(@TempDir Path work) throws Exception {
    Path data = TwoCountries.together(work.resolve("data"), "1");
    Path gml = data.resolve("auria/auria-roads.gml");
    Files.writeString(gml, Files.readString(gml).replace("#AU.N.", "#" + MARKER + "."));
    // a part of its own, a road that is missing, and one without a line
    change(
        data.resolve("borea/borea-roads.gpkg"),
        "UPDATE STR_ABS SET STR_NR = '" + MARKER + "', BELAG = '" + MARKER + "'",
        "UPDATE STR_ABS SET KN_VON = 900001, KN_NACH = 900002 WHERE ABS_NR = "
            + TwoCountries.linkAt("borea", "1", 3),
        "UPDATE STR_ABS SET GEOM = NULL WHERE ABS_NR = " + TwoCountries.linkAt("borea", "1", 2));
    Assessed assessed = assess(work, data, "connected-crossings", "\"toleranceMetres\": 5", "0.7");
    assertThat(assessed.evidence())
        .contains("ROAD_MISSING", "NOT_ON_MAIN_NETWORK", "TOO_FAR_APART")
        .contains("SEPARATE_PARTS", "LINE_WITHOUT_ENDS");
    hasOnlyPositionsOfTheList(assessed);
    for (String text : assessed.all()) {
      assertThat(text).doesNotContain("900001", "900002");
    }
  }

  @Test
  void onlyCodesWithoutMeaningGetOut(@TempDir Path work) throws Exception {
    Path data = TwoCountries.together(work.resolve("data"), "1");
    Path gml = data.resolve("auria/auria-roads.gml");
    Files.writeString(gml, Files.readString(gml).replace("#AU.N.", "#" + MARKER + "."));
    // a road without a line, one without a class, one with an unknown and one with another class
    String atCrossing = " WHERE ABS_NR = ";
    change(
        data.resolve("borea/borea-roads.gpkg"),
        "UPDATE STR_ABS SET STR_NR = '" + MARKER + "', BELAG = '" + MARKER + "'",
        "UPDATE STR_ABS SET GEOM = NULL" + atCrossing + TwoCountries.linkAt("borea", "1", 1),
        "UPDATE STR_ABS SET STR_KL = NULL" + atCrossing + TwoCountries.linkAt("borea", "1", 2),
        "UPDATE STR_ABS SET STR_KL = 'U-CODE'" + atCrossing + TwoCountries.linkAt("borea", "1", 3),
        "UPDATE STR_ABS SET STR_KL = '4'" + atCrossing + TwoCountries.linkAt("borea", "1", 5));

    Assessed assessed =
        assess(
            work,
            data,
            "comparable-crossing-classes",
            "\"codeList\": \"http://inspire.ec.europa.eu/codelist/FunctionalRoadClassValue\"",
            "0.6");
    assertThat(assessed.evidence())
        .contains("ROAD_MISSING", "CLASS_MISSING", "CLASS_NOT_EXPLAINED", "CLASS_DIFFERS")
        .contains("\"codeInUse\": \"U-CODE\"", "\"codeInUse\": \"99\"");
    hasOnlyPositionsOfTheList(assessed);
    for (String text : assessed.others()) {
      assertThat(text).doesNotContain("U-CODE");
    }
  }

  /** All evidence files together, and the report and the output of the engine. */
  private record Assessed(String evidence, List<String> others) {
    List<String> all() {
      List<String> all = new ArrayList<>(others);
      all.add(evidence);
      return all;
    }
  }

  private static void hasOnlyPositionsOfTheList(Assessed assessed) throws Exception {
    String list = Files.readString(RoadExamples.CROSSINGS);
    for (String text : assessed.all()) {
      assertThat(text).doesNotContainIgnoringCase(MARKER);
      assertThat(POSITION.matcher(text).results().map(m -> m.group())).allMatch(list::contains);
    }
  }

  /** Runs one check with the published list and model, and compares its value. */
  private static Assessed assess(Path work, Path data, String name, String parameter, String value)
      throws Exception {
    Path model = RoadExamples.ARTIFACTS.resolve("models/road-core/0.1/road-link.json");
    String parameters =
        """
        {"crossings": %s, "links": %s, "searchRadiusMetres": 50, %s}
        """
            .formatted(
                json(RoadExamples.CROSSINGS_ID, RoadExamples.CROSSINGS),
                json(
                    "https://open-fitness-framework.org/models/road-core/0.1/road-link.json",
                    model),
                parameter);
    ArtifactRef definition = PinnedDefinitions.named(name);
    Path jar = Path.of(Ofe.property("plugin.jar"));
    CommandLine ofe = new CommandLine(Files.createDirectories(work.resolve("ofe")), jar);
    Path evidence = Files.createDirectories(work.resolve("evidence"));

    CommandLine.Assessed assessed =
        ofe.assess(data, evidence, List.of(definition), parameters, RoadExamples.ARTIFACTS);

    VerifiedReport report =
        ofe.reports()
            .verify(
                assessed.jws(),
                List.of(
                    DefinitionEntry.genericOnly(
                        definition,
                        Objects.requireNonNull(
                            PluginJar.read(jar).bytes("definitions/" + name + "-0.1.json")))));
    assertThat(report.credential().offReport().assertions())
        .extracting(r -> Objects.requireNonNull(r.value()).value())
        .containsExactly(value);
    StringBuilder stored = new StringBuilder();
    try (Stream<Path> files = Files.walk(evidence)) {
      for (Path file : files.filter(Files::isRegularFile).toList()) {
        stored.append(Files.readString(file, UTF_8));
      }
    }
    return new Assessed(
        stored.toString(),
        List.of(
            new String(report.payloadBytes(), UTF_8),
            assessed.exit().stdout(),
            assessed.exit().stderr()));
  }

  private static String json(String id, Path file) throws Exception {
    return "{\"id\": \"%s\", \"digest\": {\"algorithm\": \"sha-256\", \"value\": \"%s\"}}"
        .formatted(id, Digests.sha256(Files.readAllBytes(file)).value());
  }
}
