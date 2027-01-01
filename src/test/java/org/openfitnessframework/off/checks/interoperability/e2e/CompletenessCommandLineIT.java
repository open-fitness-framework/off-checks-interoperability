package org.openfitnessframework.off.checks.interoperability.e2e;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.openfitnessframework.off.checks.interoperability.plugin.PinnedDefinitions;
import org.openfitnessframework.off.checks.interoperability.plugin.PluginJar;
import org.openfitnessframework.off.core.canon.Digests;
import org.openfitnessframework.off.core.definition.DefinitionEntry;
import org.openfitnessframework.off.core.jose.VerifiedReport;
import org.openfitnessframework.off.core.model.ArtifactRef;

/**
 * {@code ofe assess} with the check of mandatory values: no value of the data gets out, neither in
 * the evidence nor in the report or the log (PROJ-23, rule of PROJ-3).
 */
class CompletenessCommandLineIT {

  private static final String MARKER = GeoPackages.MARKER;

  @TempDir Path work;

  @Test
  void noValueOfTheDataGetsOut() throws IOException {
    Path data = Files.createDirectories(work.resolve("data"));
    byte[] model =
        """
        { "$schema": "https://json-schema.org/draft/2020-12/schema",
          "$id": "https://example.org/m", "title": "Thing", "type": "object",
          "required": ["name", "code", "state", "size"],
          "properties": { "name": { "type": "string" }, "size": { "type": "number" },
            "code": { "type": "string", "enum": ["a"] }, "state": { "type": "string" } } }
        """
            .getBytes(UTF_8);
    Files.write(data.resolve("m.json"), model);
    Files.writeString(
        data.resolve("dataset-description.json"),
        """
        { "format": "https://open-fitness-framework.org/formats/dataset-description/0.1",
          "title": "Things", "language": "en",
          "namespaces": { "t": "urn:t", "gml": "http://www.opengis.net/gml/3.2" },
          "objectTypes": [ { "file": "a.gml", "source": "t:T", "model": "m.json",
            "properties": { "name": { "from": "t:name" }, "code": { "from": "t:code" },
              "state": { "from": "t:state", "linked": { "file": "a.gml", "source": "t:V",
                "via": ["t:of", "t:with"], "to": "t:name" } } } } ] }
        """);
    Files.writeString(
        data.resolve("a.gml"),
        """
        <FeatureCollection xmlns='http://www.opengis.net/wfs/2.0' xmlns:t='urn:t'
            xmlns:gml='http://www.opengis.net/gml/3.2' xmlns:xlink='http://www.w3.org/1999/xlink'>
          <member><t:T gml:id='o1'><t:name>MARKER</t:name><t:code>MARKER</t:code></t:T></member>
          <member><t:T gml:id='o2'><t:name>MARKER-2</t:name><t:code/></t:T></member>
          <member><t:V gml:id='v1'><t:of>MARKER</t:of><t:state>MARKER-s</t:state></t:V></member>
          <member><t:V gml:id='v2'><t:of>MARKER</t:of><t:state>MARKER-t</t:state></t:V></member>
          <member><t:V gml:id='v3'><t:with xlink:href='https://example.org/MARKER?ID=MARKER-3'/>
            <t:state>MARKER</t:state></t:V></member>
        </FeatureCollection>
        """
            .replace("MARKER", MARKER));
    ArtifactRef reference = new ArtifactRef("https://example.org/m", Digests.sha256(model));
    String entry =
        "{\"id\": \"https://example.org/m\", \"digest\": {\"algorithm\": \"sha-256\", \"value\": \""
            + reference.digest().value()
            + "\"}";
    Path artifacts = Files.createDirectories(work.resolve("artifacts"));
    Files.write(artifacts.resolve("m.json"), model);
    Files.writeString(
        artifacts.resolve("artifacts.json"),
        "{\"artifacts\": [" + entry + ", \"path\": \"m.json\"}]}");
    Path evidence = Files.createDirectories(work.resolve("evidence"));
    Path jar = Path.of(Ofe.property("plugin.jar"));
    ArtifactRef definition = PinnedDefinitions.named("mandatory-element-completeness");

    CommandLine ofe = new CommandLine(Files.createDirectories(work.resolve("ofe")), jar);
    CommandLine.Assessed assessed =
        ofe.assess(
            data, evidence, List.of(definition), "{\"models\": [" + entry + "}]}", artifacts);
    VerifiedReport report =
        ofe.reports()
            .verify(
                assessed.jws(),
                List.of(
                    DefinitionEntry.genericOnly(
                        definition,
                        Objects.requireNonNull(
                            PluginJar.read(jar)
                                .bytes("definitions/mandatory-element-completeness-0.1.json")))));

    // both names and one code of eight values; no clear state, and nobody says where the size is
    assertThat(report.credential().offReport().assertions())
        .extracting(r -> Objects.requireNonNull(r.value()).value())
        .containsExactly("0.375");
    StringBuilder stored = new StringBuilder();
    try (Stream<Path> files = Files.walk(evidence)) {
      for (Path file : files.filter(Files::isRegularFile).toList()) {
        stored.append(Files.readString(file, UTF_8));
      }
    }
    String text = stored.toString();
    assertThat(text)
        .contains("VALUE_MISSING", "VALUE_AMBIGUOUS", "ELEMENT_NOT_LOCATED", "REFERENCE_NOT_FOUND");
    for (String output :
        List.of(
            text,
            new String(report.payloadBytes(), UTF_8),
            assessed.exit().stdout(),
            assessed.exit().stderr())) {
      assertThat(output).doesNotContainIgnoringCase(MARKER);
    }
    assertThat(assessed.exit().stderr()).as("the engine's log").contains("report.issued");
  }
}
