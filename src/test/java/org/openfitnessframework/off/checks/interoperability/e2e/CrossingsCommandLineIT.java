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
 * The check of crossings with the released {@code ofe} JAR and the published artifact directory: no
 * name of a node, coordinate or other value of the data is in any evidence, report or log (PROJ-12
 * AC-12).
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
    Path model = RoadExamples.ARTIFACTS.resolve("models/road-core/0.1/road-link.json");
    String parameters =
        """
        {"crossings": %s, "links": %s, "toleranceMetres": 5, "searchRadiusMetres": 50}
        """
            .formatted(
                json(RoadExamples.CROSSINGS_ID, RoadExamples.CROSSINGS),
                json(
                    "https://open-fitness-framework.org/models/road-core/0.1/road-link.json",
                    model));
    ArtifactRef definition = PinnedDefinitions.named("connected-crossings");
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
                            PluginJar.read(jar)
                                .bytes("definitions/connected-crossings-0.1.json")))));
    assertThat(report.credential().offReport().assertions())
        .extracting(r -> Objects.requireNonNull(r.value()).value())
        .containsExactly("0.7");
    StringBuilder stored = new StringBuilder();
    try (Stream<Path> files = Files.walk(evidence)) {
      for (Path file : files.filter(Files::isRegularFile).toList()) {
        stored.append(Files.readString(file, UTF_8));
      }
    }
    assertThat(stored)
        .contains("ROAD_MISSING", "NOT_ON_MAIN_NETWORK", "TOO_FAR_APART")
        .contains("SEPARATE_PARTS", "LINE_WITHOUT_ENDS");
    List<String> texts =
        new ArrayList<>(
            List.of(
                stored.toString(),
                new String(report.payloadBytes(), UTF_8),
                assessed.exit().stdout(),
                assessed.exit().stderr()));
    String list = Files.readString(RoadExamples.CROSSINGS);
    for (String text : texts) {
      assertThat(text).doesNotContainIgnoringCase(MARKER).doesNotContain("900001", "900002");
      assertThat(POSITION.matcher(text).results().map(m -> m.group())).allMatch(list::contains);
    }
  }

  private static String json(String id, Path file) throws Exception {
    return "{\"id\": \"%s\", \"digest\": {\"algorithm\": \"sha-256\", \"value\": \"%s\"}}"
        .formatted(id, Digests.sha256(Files.readAllBytes(file)).value());
  }
}
