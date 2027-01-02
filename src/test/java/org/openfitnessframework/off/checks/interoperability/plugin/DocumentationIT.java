package org.openfitnessframework.off.checks.interoperability.plugin;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.openfitnessframework.off.checks.interoperability.e2e.GeoPackages;
import org.openfitnessframework.off.checks.interoperability.e2e.ParksAndTrees;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness.Assessment;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness.RecordResult;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness.Snapshot;
import org.openfitnessframework.off.checks.interoperability.plugin.EngineHarness.Statement;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.OffJson;
import org.openfitnessframework.off.core.model.ExecutionStatus;

/** The checks of documentation in the packaged JAR, through the real engine (PROJ-8). */
class DocumentationIT {

  private static final Statement[] ALL = {
    Statement.of(PinnedDefinitions.named("key-element-documentation")),
    Statement.of(PinnedDefinitions.named("element-documentation")),
    Statement.of(PinnedDefinitions.named("code-documentation"))
  };

  private static EngineHarness harness;

  @TempDir Path dir;

  @BeforeAll
  static void load() {
    harness = EngineHarness.forPackagedJar();
  }

  @AfterAll
  static void close() {
    harness.close();
  }

  private static List<RecordResult> assess(Path folder, String... files) {
    return harness.assess(Assessment.of(Snapshot.directory(folder, files), ALL)).records();
  }

  /** One dataset of the example. */
  private List<RecordResult> example(String dataset) {
    String folder = dataset + "/";
    return assess(
        dir.resolve(dataset),
        ParksAndTrees.FILES.stream()
            .filter(f -> f.startsWith(folder))
            .map(f -> f.substring(folder.length()))
            .toArray(String[]::new));
  }

  private static String value(RecordResult record) {
    return Objects.requireNonNull(record.value()).value();
  }

  private static JsonObject json(String text) {
    return (JsonObject)
        OffJson.parse(text.getBytes(java.nio.charset.StandardCharsets.UTF_8)).value();
  }

  private static String evidence(RecordResult record) {
    return record.evidence().getFirst().text().replaceAll("\\s", "");
  }

  private static String counts(RecordResult record) {
    String text = evidence(record);
    return text.substring(text.indexOf("\"counts\":"), text.indexOf(",\"gaps\":"));
  }

  @Test
  void bothFormatsOfTheExampleGiveTheSameResult() {
    ParksAndTrees.create(dir);
    List<RecordResult> gml = example("gml");
    List<RecordResult> geoPackage = example("geopackage");

    for (List<RecordResult> records : List.of(gml, geoPackage)) {
      for (RecordResult elements : records.subList(0, 2)) {
        assertThat(value(elements)).isEqualTo("1");
        assertThat(elements.details())
            .isEqualTo(
                json(
                    """
                    {"explainedKeyElements": "13", "keyElements": "13",
                     "explainedElements": "22", "elements": "22"}
                    """));
      }
      assertThat(value(records.get(2))).isEqualTo("0.833333333333");
      assertThat(records.get(2).details())
          .isEqualTo(
              json(
                  """
                  {"explainedCodes": "5", "codes": "6", "objectsWithExplainedCode": "5",
                   "objectsWithoutExplainedCode": "1"}
                  """));
      assertThat(records).allMatch(r -> evidence(r).contains("\"hints\":[]"));
    }
    for (int i = 0; i < ALL.length; i++) {
      assertThat(counts(gml.get(i))).isEqualTo(counts(geoPackage.get(i)));
    }
    assertThat(evidence(gml.get(2))).contains("\"codeInUse\":\"unknown\"");
    assertThat(evidence(geoPackage.get(2))).contains("\"codeInUse\":\"99\"");
  }

  @Test
  void aGapInBothFormatsGivesTheSameResult() throws IOException {
    ParksAndTrees.create(dir);
    for (String dataset : List.of("gml", "geopackage")) {
      Path model = dir.resolve(dataset + "/models/park.json");
      String text = Files.readString(model);
      String explained = "\"description\": \"Street and house number.\"";
      assertThat(text).contains(explained);
      Files.writeString(model, text.replace(explained, "\"description\": \"street\""));
      List<RecordResult> records = example(dataset);
      assertThat(value(records.get(0))).isEqualTo("1");
      assertThat(value(records.get(1))).isEqualTo("0.954545454545");
      assertThat(evidence(records.get(1))).contains("\"code\":\"REPEATS_NAME\"", "\"count\":1,");
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"gpkg", "gml"})
  void theUnknownCodeOfAClassColumnIsTheOnlyGap(String format) throws IOException {
    StringBuilder gml =
        new StringBuilder(
            "<C xmlns:t='urn:t' xmlns:gml='http://www.opengis.net/gml/3.2'"
                + " xmlns='http://www.opengis.net/wfs/2.0'>");
    Object[][] rows = new Object[340][];
    for (int i = 0; i < rows.length; i++) {
      String code = i % 14 == 3 && i < 24 * 14 ? "99" : Integer.toString(i % 4 + 1);
      rows[i] = new Object[] {code};
      gml.append("<member><t:T gml:id='o").append(i + 1).append("'><t:CLASS>").append(code);
      gml.append("</t:CLASS></t:T></member>");
    }
    Files.writeString(dir.resolve("a.gml"), gml.append("</C>"));
    GeoPackages.table(dir.resolve("a.gpkg"), "T", List.of("CLASS"), rows);
    Files.writeString(
        dir.resolve("m.json"),
        """
        { "$schema": "https://json-schema.org/draft/2020-12/schema",
          "$id": "https://example.org/m", "type": "object", "properties": {
            "class": { "title": "Class of the thing", "type": "string", "oneOf": [
              { "const": "a", "title": "First" }, { "const": "b", "title": "Second" },
              { "const": "c", "title": "Third" }, { "const": "d", "title": "Fourth" } ] } } }
        """);
    String prefix = format.equals("gml") ? "t:" : "";
    Files.writeString(
        dir.resolve("dataset-description.json"),
        """
        { "format": "https://open-fitness-framework.org/formats/dataset-description/0.1",
          "title": "Things", "language": "en", "namespaces": { "t": "urn:t" },
          "objectTypes": [ { "file": "a.%s", "source": "%sT", "model": "m.json",
            "properties": { "class": { "from": "%sCLASS",
              "codes": { "1": "a", "2": "b", "3": "c", "4": "d", "99": "" } } } } ] }
        """
            .formatted(format, prefix, prefix));

    RecordResult codes = assess(dir, "a." + format, "m.json", "dataset-description.json").get(2);

    assertThat(value(codes)).isEqualTo("0.8");
    assertThat(codes.details())
        .isEqualTo(
            json(
                """
                {"explainedCodes": "4", "codes": "5", "objectsWithExplainedCode": "316",
                 "objectsWithoutExplainedCode": "24"}
                """));
    String object = format.equals("gml") ? "\"o4\"" : "4";
    assertThat(evidence(codes))
        .contains(
            "\"count\":1,\"occurrences\":[{\"place\":{\"file\":\"a."
                + format
                + "\",\"type\":\""
                + prefix
                + "T\",\"property\":\""
                + prefix
                + "CLASS\",\"object\":"
                + object
                + "},\"codeInUse\":\"99\",\"measured\":[{\"name\":\"objects\",\"value\":24,")
        .containsOnlyOnce("codeInUse");
  }

  @Test
  void invalidInputGivesNoValueInAllThree() throws IOException {
    Files.writeString(dir.resolve("dataset-description.json"), "{}");
    for (RecordResult record : assess(dir, "dataset-description.json")) {
      assertThat(record.status()).isEqualTo(ExecutionStatus.INCONCLUSIVE);
      assertThat(record.value()).isNull();
      assertThat(record.limitations()).containsExactly("DESCRIPTION_INVALID");
      assertThat(evidence(record)).contains("\"code\":\"MEMBER_MISSING\"");
    }
  }

  @Test
  void noDefinitionNamesADataModel() {
    PluginJar jar = PluginJar.read(Path.of(System.getProperty("plugin.jar")));
    List<String> definitions =
        jar.names().stream().filter(n -> n.matches("definitions/.+")).toList();
    assertThat(definitions).hasSizeGreaterThanOrEqualTo(3);
    for (String name : definitions) {
      String text =
          new String(
              Objects.requireNonNull(jar.bytes(name)), java.nio.charset.StandardCharsets.UTF_8);
      // a code whose name PROJ-12 AC-11 fixes
      assertThat(text.replace("ROAD_MISSING", ""))
          .as(name)
          .doesNotContainIgnoringCase("inspire")
          .doesNotContainIgnoringCase("road")
          .doesNotContainIgnoringCase("transport");
    }
  }
}
