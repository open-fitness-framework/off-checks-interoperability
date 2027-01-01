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
 * The check of PROJ-7 with the released {@code ofe} JAR: a marker in the data, also as the name of
 * a reference system, is in no evidence, report or log.
 */
class SpatialReferenceCommandLineIT {

  private static final String MARKER = GeoPackages.MARKER;

  @Test
  void noValueFromTheDataGetsOut(@TempDir Path work) throws Exception {
    Path data = ParksAndTrees.create(Files.createDirectories(work.resolve("data")));
    Path gml = data.resolve("gml/parks-and-trees.gml");
    Files.writeString(
        gml,
        Files.readString(gml)
            .replace("http://www.opengis.net/def/crs/EPSG/0/25832", MARKER)
            .replace("Garden club", MARKER));
    try (Connection connection =
            DriverManager.getConnection("jdbc:sqlite:" + data.resolve("geopackage/green.gpkg"));
        Statement statement = connection.createStatement()) {
      statement.execute(
          "UPDATE gpkg_spatial_ref_sys SET srs_name = '%1$s', organization = '%1$s', definition ="
                  .formatted(MARKER)
              + " '%1$s', description = '%1$s'".formatted(MARKER));
      statement.execute("UPDATE tree_register SET SPONSOR = '" + MARKER + "'");
    }
    ArtifactRef definition = PinnedDefinitions.named("spatial-reference-consistency");
    Path jar = Path.of(Ofe.property("plugin.jar"));
    byte[] document =
        Objects.requireNonNull(
            PluginJar.read(jar).bytes("definitions/spatial-reference-consistency-0.1.json"));
    CommandLine ofe = new CommandLine(Files.createDirectories(work.resolve("ofe")), jar);
    Path evidence = Files.createDirectories(work.resolve("evidence"));

    CommandLine.Assessed assessed = ofe.assess(data, evidence, List.of(definition));

    VerifiedReport report =
        ofe.reports()
            .verify(assessed.jws(), List.of(DefinitionEntry.genericOnly(definition, document)));
    AssertionRecord record = report.credential().offReport().assertions().getFirst();
    assertThat(Objects.requireNonNull(record.value()).value()).isEqualTo("0");
    StringBuilder stored = new StringBuilder();
    try (Stream<Path> files = Files.walk(evidence)) {
      for (Path file : files.filter(Files::isRegularFile).toList()) {
        stored.append(Files.readString(file, UTF_8));
      }
    }
    assertThat(stored.toString().replaceAll("\\s", ""))
        .contains("\"counts\":{\"total\":8,\"met\":0,\"notAssessable\":0}")
        .contains("\"code\":\"CRS_UNKNOWN\"");
    for (String text :
        List.of(
            stored.toString(),
            new String(report.payloadBytes(), UTF_8),
            assessed.exit().stdout(),
            assessed.exit().stderr())) {
      assertThat(text).doesNotContainIgnoringCase(MARKER);
    }
  }
}
