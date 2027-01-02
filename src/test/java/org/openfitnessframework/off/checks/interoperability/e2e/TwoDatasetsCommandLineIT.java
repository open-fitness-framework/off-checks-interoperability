package org.openfitnessframework.off.checks.interoperability.e2e;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.openfitnessframework.off.checks.interoperability.plugin.PinnedDefinitions;
import org.openfitnessframework.off.checks.interoperability.plugin.PluginJar;
import org.openfitnessframework.off.core.definition.DefinitionEntry;
import org.openfitnessframework.off.core.jose.VerifiedReport;
import org.openfitnessframework.off.core.model.ArtifactRef;
import org.openfitnessframework.off.core.model.AssertionRecord;

/**
 * The two checks of PROJ-11 with the released {@code ofe} JAR: no identifier, coordinate or name of
 * a reference system from the data is in any evidence, report or log.
 */
class TwoDatasetsCommandLineIT {

  private static final String MARKER = GeoPackages.MARKER;
  private static final String NORTHING = "5607319";
  private static final String EASTING = "50731";

  @Test
  void noValueFromTheDataGetsOut(@TempDir Path work) throws Exception {
    Path data = Files.createDirectories(work.resolve("data"));
    for (String copy : List.of("one", "two")) {
      // the same parks and trees twice, so that their numbers clash
      ParksAndTrees.create(Files.createDirectories(data.resolve(copy)));
      Path gml = data.resolve(copy + "/gml/parks-and-trees.gml");
      Files.writeString(gml, Files.readString(gml).replace("N-1", MARKER));
      try (Connection connection =
              DriverManager.getConnection(
                  "jdbc:sqlite:" + data.resolve(copy + "/geopackage/green.gpkg"));
          Statement statement = connection.createStatement()) {
        statement.execute("UPDATE green_space SET GS_NO = '" + MARKER + "'");
      }
    }
    Path gml = data.resolve("one/gml/parks-and-trees.gml");
    Files.writeString(
        gml,
        Files.readString(gml)
            .replaceAll("50001(\\d) 5600010", NORTHING + " " + EASTING + "$1")
            .replaceFirst("http://www.opengis.net/def/crs/EPSG/0/25832", MARKER));
    List<ArtifactRef> definitions =
        List.of(
            PinnedDefinitions.named("common-reference-system"),
            PinnedDefinitions.named("combined-identifier-uniqueness"));
    Path jar = Path.of(Ofe.property("plugin.jar"));
    CommandLine ofe = new CommandLine(Files.createDirectories(work.resolve("ofe")), jar);
    Path evidence = Files.createDirectories(work.resolve("evidence"));

    CommandLine.Assessed assessed = ofe.assess(data, evidence, definitions);

    VerifiedReport report =
        ofe.reports()
            .verify(
                assessed.jws(),
                List.of(
                    entry(jar, definitions.get(0), "common-reference-system"),
                    entry(jar, definitions.get(1), "combined-identifier-uniqueness")));
    List<AssertionRecord> records = report.credential().offReport().assertions();
    assertThat(records.stream().map(r -> Objects.requireNonNull(r.value()).value()))
        .containsExactly("0.75", "0");
    StringBuilder stored = new StringBuilder();
    try (Stream<Path> files = Files.walk(evidence)) {
      for (Path file : files.filter(Files::isRegularFile).toList()) {
        stored.append(Files.readString(file, UTF_8));
      }
    }
    assertThat(stored)
        .contains("AXES_SWAPPED", "SYSTEM_UNKNOWN", "NOT_UNIQUE_ACROSS_DATASETS", "PREFIX_MISSING")
        .contains("one/gml/parks-and-trees.gml", "two/geopackage/green.gpkg");
    for (String text :
        List.of(
            stored.toString(),
            new String(report.payloadBytes(), UTF_8),
            assessed.exit().stdout(),
            assessed.exit().stderr())) {
      assertThat(text)
          .doesNotContainIgnoringCase(MARKER)
          .doesNotContain(NORTHING)
          .doesNotContain(EASTING);
    }
  }

  private static DefinitionEntry entry(Path jar, ArtifactRef definition, String name)
      throws Exception {
    return DefinitionEntry.genericOnly(
        definition,
        Objects.requireNonNull(PluginJar.read(jar).bytes("definitions/" + name + "-0.1.json")));
  }
}
