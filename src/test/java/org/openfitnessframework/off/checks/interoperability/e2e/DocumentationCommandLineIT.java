package org.openfitnessframework.off.checks.interoperability.e2e;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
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

/**
 * The marker test of the checks of documentation, with the packaged JAR and the released engine: a
 * code may appear in the evidence, any other value from the data must not (PROJ-8 AC-12).
 */
class DocumentationCommandLineIT {

  private static final String CODE = "zz-code-51c8";
  private static final String MARKER = GeoPackages.MARKER;
  private static final int OBJECTS = 120;

  private static final String EXPLAINED = "\"title\": \"Says more\", \"type\": \"string\"";

  /** Columns or properties: a code, then one of each other kind, then two without explanation. */
  private static final List<String> NAMES =
      List.of("code", "id", "ref", "text", "size", "day", "one", "two", "silent", "unknown");

  @TempDir Path work;

  private static String description(String file, String prefix, String more) {
    return """
    { "format": "https://open-fitness-framework.org/formats/dataset-description/0.1",
      "title": "Things", "language": "en",
      "namespaces": { "t": "urn:t", "gml": "http://www.opengis.net/gml/3.2" },
      "objectTypes": [ { "file": "FILE", "source": "Pthings", "model": "m.json",
        "properties": { "joined": { "from": ["Pone", "Ptwo"], "separator": "-" } },
        "additions": {
          "Pcode": { EXPLAINED, "enum": ["a"] },
          "Pid": { EXPLAINED, "x-ogc-role": "id" },
          "Pref": { EXPLAINED, "x-ogc-role": "reference" },
          "Ptext": { EXPLAINED },
          "Psize": { "title": "Says more", "type": "number", "x-ogc-unit": "m" },
          "Pday": { EXPLAINED, "format": "date" },
          "Psilent": { "type": "string" }MORE } } ] }
    """
        .replace("EXPLAINED", EXPLAINED)
        .replace("FILE", file)
        .replace("\"P", "\"" + prefix)
        .replace("MORE", more);
  }

  private static String value(String name) {
    return switch (name) {
      case "code" -> CODE;
      case "size" -> GeoPackages.MARKER_NUMBER;
      default -> MARKER;
    };
  }

  private static void model(Path folder) throws IOException {
    Files.writeString(
        folder.resolve("m.json"),
        """
        { "$schema": "https://json-schema.org/draft/2020-12/schema",
          "$id": "https://example.org/m", "title": "Thing", "type": "object",
          "properties": { "joined": { "title": "Two fields", "type": "string" } } }
        """);
  }

  private void geoPackage(Path folder) throws IOException {
    model(folder);
    Files.writeString(folder.resolve("dataset-description.json"), description("a.gpkg", "", ""));
    Object[][] rows = new Object[OBJECTS][];
    for (int i = 0; i < OBJECTS; i++) {
      rows[i] = NAMES.stream().map(DocumentationCommandLineIT::value).toArray();
    }
    GeoPackages.table(folder.resolve("a.gpkg"), "things", NAMES, rows);
  }

  private void gml(Path folder) throws IOException {
    model(folder);
    Files.writeString(
        folder.resolve("dataset-description.json"),
        description("a.gml", "t:", ", \"t:parts/t:named\": { " + EXPLAINED + " }"));
    StringBuilder text =
        new StringBuilder(
            "<FeatureCollection xmlns='http://www.opengis.net/wfs/2.0' xmlns:t='urn:t'"
                + " xmlns:gml='http://www.opengis.net/gml/3.2'>");
    for (int i = 0; i < OBJECTS; i++) {
      text.append("<member><t:things gml:id='o").append(i).append("'>");
      for (String name : NAMES) {
        text.append("<t:%1$s t:a='%3$s'>%2$s</t:%1$s>".formatted(name, value(name), MARKER));
      }
      text.append(
          "<t:parts><t:named>%1$s</t:named><t:other>%1$s</t:other></t:parts>".formatted(MARKER));
      text.append("</t:things></member>");
    }
    Files.writeString(folder.resolve("a.gml"), text.append("</FeatureCollection>"));
  }

  @Test
  void onlyCodesGetOut() throws IOException {
    Path data = Files.createDirectories(work.resolve("data"));
    geoPackage(Files.createDirectories(data.resolve("geopackage")));
    gml(Files.createDirectories(data.resolve("gml")));
    Path evidence = Files.createDirectories(work.resolve("evidence"));
    Path jar = Path.of(Ofe.property("plugin.jar"));
    List<ArtifactRef> definitions =
        Stream.of("code-documentation", "element-documentation", "key-element-documentation")
            .map(PinnedDefinitions::named)
            .toList();
    List<DefinitionEntry> entries = new ArrayList<>();
    for (ArtifactRef definition : definitions) {
      String name = definition.id().replaceAll(".*/defs/(.*)/(.*)", "definitions/$1-$2.json");
      entries.add(
          DefinitionEntry.genericOnly(
              definition, Objects.requireNonNull(PluginJar.read(jar).bytes(name))));
    }

    CommandLine ofe = new CommandLine(Files.createDirectories(work.resolve("ofe")), jar);
    CommandLine.Assessed assessed = ofe.assess(data, evidence, definitions);
    VerifiedReport report = ofe.reports().verify(assessed.jws(), entries);

    assertThat(report.credential().offReport().assertions())
        .extracting(r -> Objects.requireNonNull(r.value()).value())
        // no code is explained; of 11 elements in the table and 12 in GML, "silent" and "unknown"
        // are not: 19 of 23; key in each are the type, code, id, ref, size and unknown: 10 of 12
        .containsExactly("0", "0.826086956521", "0.833333333333");
    StringBuilder stored = new StringBuilder();
    try (Stream<Path> files = Files.walk(evidence)) {
      for (Path file : files.filter(Files::isRegularFile).toList()) {
        stored.append(Files.readString(file, UTF_8));
      }
    }
    String evidenceText = stored.toString();
    assertThat(evidenceText.replaceAll("\\s", ""))
        .contains("\"codeInUse\":\"" + CODE + "\"")
        .contains("\"code\":\"LOOKS_LIKE_CODES\"", "\"code\":\"PARTS_NOT_DESCRIBED\"")
        .contains("\"property\":\"t:parts/t:other\"");
    String payload = new String(report.payloadBytes(), UTF_8);
    for (String text :
        List.of(evidenceText, payload, assessed.exit().stdout(), assessed.exit().stderr())) {
      assertThat(text).doesNotContainIgnoringCase(MARKER).doesNotContain(GeoPackages.MARKER_NUMBER);
    }
    // the code is in the evidence only
    for (String text : List.of(payload, assessed.exit().stdout(), assessed.exit().stderr())) {
      assertThat(text).doesNotContain(CODE);
    }
    assertThat(assessed.exit().stderr()).as("the engine's log").contains("report.issued");
  }
}
