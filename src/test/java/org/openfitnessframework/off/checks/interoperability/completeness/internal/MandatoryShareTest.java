package org.openfitnessframework.off.checks.interoperability.completeness.internal;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.openfitnessframework.off.checks.interoperability.completeness.internal.Completeness.Run;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.Data;
import org.openfitnessframework.off.core.json.JsonArray;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.JsonString;
import org.openfitnessframework.off.core.json.OffJson;
import org.openfitnessframework.off.core.model.ArtifactRef;
import org.openfitnessframework.off.core.model.ExecutionStatus;

/** What counts, what is there, what the evidence lists (PROJ-23 AC-11 to AC-17, AC-25, ECs). */
class MandatoryShareTest {

  /** Two mandatory properties and one that is not. */
  private static final String PROPERTIES =
      """
      "a": { "type": "string" }, "b": { "type": "string" }, "c": { "type": "string" }
      """;

  @TempDir Path root;
  private Path dir;
  private Path output;
  private Path pins;

  @BeforeEach
  void folders() throws IOException {
    dir = Files.createDirectory(root.resolve("data"));
    output = Files.createDirectory(root.resolve("output"));
    pins = Files.createDirectory(root.resolve("pins"));
  }

  /** A model {@code https://example.org/<name>}, next to the data and as a pinned file. */
  private Path model(String name, String required) {
    String text =
        """
        { "$schema": "https://json-schema.org/draft/2020-12/schema",
          "$id": "https://example.org/%1$s", "title": "Model %1$s", "type": "object",
          "required": [%2$s],
          "properties": { %3$s } }
        """
            .formatted(name, required, PROPERTIES);
    Data.write(dir.resolve(name + ".json"), text);
    Data.write(pins.resolve(name + ".json"), text);
    return pins.resolve(name + ".json");
  }

  private static String type(String source, String model, String... properties) {
    StringBuilder text = new StringBuilder(", \"model\": \"" + model + ".json\"");
    text.append(", \"properties\": { ");
    for (int i = 0; i < properties.length; i++) {
      text.append(i == 0 ? "" : ", ")
          .append('"')
          .append(properties[i])
          .append("\": { \"from\": \"");
      text.append(properties[i]).append("\" }");
    }
    return Data.type("a.gpkg", source, text.append(" }").toString());
  }

  /** Tables with the columns a and b and these rows. */
  private void tables(Map<String, String> rows) {
    Data.geoPackage(dir.resolve("a.gpkg"));
    rows.forEach((name, values) -> {
      Data.change(dir.resolve("a.gpkg"), "CREATE TABLE " + name + " (a, b)", Data.listed(name));
      if (!values.isEmpty()) {
        Data.change(dir.resolve("a.gpkg"), "INSERT INTO " + name + " VALUES " + values);
      }
    });
  }

  private void describe(String... types) {
    Data.description(dir, String.join(",", types));
  }

  private Run run(Path... models) {
    return Completeness.run(dir, output, Completeness.pinned(models));
  }

  // ---- the share -----------------------------------------------------------------------------

  @Test
  void everythingIsThere() {
    Path model = model("m", "\"a\", \"b\"");
    tables(Map.of("T", "('x', 1), ('y', 2)"));
    describe(type("T", "m", "a", "b"));

    Run run = run(model);

    assertThat(run.value()).isEqualTo("1");
    assertThat(run.numbers()).isEqualTo("4/4 2/2");
    assertThat(run.evidence())
        .contains("\"counts\":{\"total\":4,\"met\":4,\"notAssessable\":0}")
        .contains("\"gaps\":[],", "\"hints\":[],");
  }

  @Test
  void gapsOfSingleObjectsHaveTheirAddress() {
    Path model = model("m", "\"a\", \"b\"");
    tables(Map.of("T", "('x', 1), (NULL, 2), ('y', ''), (NULL, 4)"));
    describe(type("T", "m", "a", "b"));

    Run run = run(model);

    assertThat(run.value()).isEqualTo("0.625");
    assertThat(run.numbers()).isEqualTo("5/8 0/2");
    assertThat(run.groups()).containsExactly("VALUE_MISSING 2", "VALUE_MISSING 1");
    assertThat(run.gaps())
        .contains("{\"file\":\"a.gpkg\",\"type\":\"T\",\"property\":\"a\",\"object\":2}")
        .contains("{\"file\":\"a.gpkg\",\"type\":\"T\",\"property\":\"a\",\"object\":4}")
        .contains("{\"file\":\"a.gpkg\",\"type\":\"T\",\"property\":\"b\",\"object\":3}");
  }

  @Test
  void aWholeElementIsListedOnceAndCountsForAllObjects() {
    Path model = model("m", "\"a\", \"b\"");
    tables(Map.of("T", "(NULL, 1), (NULL, 2), ('', 3)"));
    describe(type("T", "m", "a"));

    Run run = run(model);

    assertThat(run.value()).isEqualTo("0");
    assertThat(run.numbers()).isEqualTo("0/6 0/2");
    assertThat(run.groups()).containsExactly("ELEMENT_NEVER_FILLED 3", "ELEMENT_NOT_LOCATED 3");
    assertThat(run.gaps())
        .containsOnlyOnce("\"property\":\"a\"")
        .containsOnlyOnce("\"property\":\"b\"");
    assertThat(run.evidence()).contains("\"counts\":{\"total\":6,\"met\":0,");
    assertThat(run.gaps())
        .contains("\"measured\":[{\"name\":\"objects\",\"value\":3,\"unit\":\"1\"}]");
  }

  @Test
  void twoTablesWithTheSameModelBothCountAndOthersDoNot() {
    Path model = model("m", "\"a\", \"b\"");
    model("other", "\"a\", \"b\"");
    tables(
        Map.of("T", "('x', 1)", "U", "('y', NULL), ('z', 1)", "V", "(NULL, NULL)", "W", "(1, 1)"));
    describe(
        type("T", "m", "a", "b"),
        type("U", "m", "a", "b"),
        type("V", "other", "a"),
        Data.type("a.gpkg", "W", ""));

    Run run = run(model);

    // a has every value in both tables, b does not
    assertThat(run.numbers()).isEqualTo("5/6 1/2");
    assertThat(run.groups()).containsExactly("VALUE_MISSING 1");
  }

  @Test
  void twoPropertiesMayBeInTheSameColumn() {
    Path model = model("m", "\"a\", \"b\"");
    tables(Map.of("T", "('x', NULL)"));
    describe(type("T", "m", "a", "b").replace("\"from\": \"b\"", "\"from\": \"a\""));
    assertThat(run(model).numbers()).isEqualTo("2/2 2/2");
  }

  @Test
  void severalDatasetsAreCountedTogether() throws IOException {
    Path model = model("m", "\"a\"");
    tables(Map.of("T", "('x', 1)"));
    describe(type("T", "m", "a"));
    Path all = Files.createDirectory(root.resolve("all"));
    for (String name : List.of("one", "two")) {
      Path folder = Files.createDirectory(all.resolve(name));
      for (String file : List.of("a.gpkg", "m.json", "dataset-description.json")) {
        Files.copy(dir.resolve(file), folder.resolve(file));
      }
    }
    Data.change(all.resolve("two/a.gpkg"), "UPDATE T SET a = NULL");

    Run run = Completeness.run(all, output, Completeness.pinned(model));

    assertThat(run.numbers()).isEqualTo("1/2 0/1");
    assertThat(run.gaps()).contains("\"file\":\"two/a.gpkg\"");
  }

  // ---- missing object types ------------------------------------------------------------------

  @ParameterizedTest
  @CsvSource({"true", "false"})
  void aModelWithoutObjectsCountsLikeTheLargestTable(boolean described) {
    Path links = model("links", "\"a\", \"b\"");
    Path nodes = model("nodes", "\"a\"");
    tables(Map.of("T", "('x', 1), ('y', 2), ('z', 3)", "U", "('x', 1)", "N", ""));
    describe(
        described
            ? new String[] {
              type("T", "links", "a", "b"), type("U", "links", "a", "b"), type("N", "nodes", "a")
            }
            : new String[] {type("T", "links", "a", "b"), type("U", "links", "a", "b")});

    Run run = run(links, nodes);

    // 4 objects with two values, and 3 as in the largest table with one each
    assertThat(run.numbers()).isEqualTo("8/11 2/3");
    assertThat(run.groups()).contains("OBJECT_TYPE_MISSING 3");
    assertThat(run.evidence()).contains("\"counts\":{\"total\":11,\"met\":8,");
    assertThat(run.gaps())
        .containsOnlyOnce("\"place\":{\"type\":\"Model nodes\"}")
        .contains("\"measured\":[{\"name\":\"objects\",\"value\":3,\"unit\":\"1\"}]");
  }

  @Test
  void withoutObjectsOrMandatoryPropertiesThereIsNothingToAssess() {
    Path model = model("m", "\"a\", \"b\"");
    Path free = model("free", "");
    tables(Map.of("T", "", "F", "('x', NULL)"));

    describe(type("T", "m", "a", "b"));
    Run empty = run(model);
    describe(type("F", "free", "a", "b"));
    Run optional = run(free);

    for (Run run : List.of(empty, optional)) {
      assertThat(run.status()).isEqualTo(ExecutionStatus.INCONCLUSIVE);
      assertThat(run.value()).isNull();
      assertThat(run.limitations()).containsExactly("NOTHING_TO_ASSESS");
      assertThat(run.gaps()).startsWith("\"gaps\":[]");
    }
    assertThat(empty.numbers()).isEqualTo("0/0 0/2");
    assertThat(optional.numbers()).isEqualTo("0/0 0/0");
  }

  @Test
  void aModelWithoutMandatoryPropertiesAddsNothing() {
    Path model = model("m", "\"a\"");
    Path free = model("free", "");
    tables(Map.of("T", "('x', 1)"));
    describe(type("T", "m", "a"));
    assertThat(run(model, free).numbers()).isEqualTo("1/1 1/1");
  }

  // ---- links ---------------------------------------------------------------------------------

  @Test
  void valuesThroughLinksAreMissingWithReasonAmbiguousOrThere() {
    Path model = model("m", "\"a\"");
    Data.gml(
        dir.resolve("a.gml"),
        "<t:T gml:id='o1'/>",
        "<t:T gml:id='o2'/>",
        "<t:T gml:id='o3'/>",
        "<t:T gml:id='o4'/>",
        "<t:V gml:id='v1'><t:of xlink:href='#o1'/><t:of xlink:href='#o2'/><t:c>A</t:c></t:V>",
        "<t:V gml:id='v2'><t:of xlink:href='#o2'/><t:of xlink:href='#x'/><t:c>B</t:c></t:V>",
        "<t:V gml:id='v3'><t:of xlink:href='#o3'/><t:c nilReason='unknown'/></t:V>");
    describe(
        Data.type(
            "a.gml",
            "t:T",
            """
            , "model": "m.json", "properties": { "a": { "from": "t:c",
              "linked": { "file": "a.gml", "source": "t:V", "via": "t:of" } } }
            """));

    Run run = run(model);

    assertThat(run.numbers()).isEqualTo("1/4 0/1");
    assertThat(run.groups())
        .containsExactly(
            "VALUE_MISSING 1",
            "VALUE_MISSING_WITH_REASON 1",
            "VALUE_AMBIGUOUS 1",
            "LINK_AMBIGUOUS 1",
            "REFERENCE_NOT_FOUND 1");
    assertThat(run.hints())
        .contains(
            "{\"place\":{\"file\":\"a.gml\",\"type\":\"t:T\",\"property\":\"a\",\"object\":\"v2\"},"
                + "\"measured\":[{\"name\":\"references\",\"value\":1,\"unit\":\"1\"}]}");
  }

  @Test
  void aPropertyThatIsNeverClearIsListedByObject() {
    Path model = model("m", "\"a\"");
    Data.gml(
        dir.resolve("a.gml"),
        "<t:T gml:id='o1'/>",
        "<t:V><t:of xlink:href='#o1'/><t:c>A</t:c></t:V>",
        "<t:V><t:of xlink:href='#o1'/><t:c>B</t:c></t:V>");
    describe(
        Data.type(
            "a.gml",
            "t:T",
            """
            , "model": "m.json", "properties": { "a": { "from": "t:c",
              "linked": { "file": "a.gml", "source": "t:V", "via": "t:of" } } }
            """));
    Run run = run(model);
    assertThat(run.value()).isEqualTo("0");
    assertThat(run.groups()).containsExactly("VALUE_AMBIGUOUS 1", "LINK_AMBIGUOUS 1");
  }

  // ---- models --------------------------------------------------------------------------------

  @Test
  void onlyTheModelOfTheParametersSaysWhatIsMandatory() throws IOException {
    Path model = model("m", "\"a\", \"b\"");
    tables(Map.of("T", "('x', 1)", "U", "('x', 1)"));
    describe(type("T", "m", "a"), type("U", "m", "a"));
    // the provider takes b out of their copy (EC-7)
    String text = Files.readString(dir.resolve("m.json"), UTF_8);
    Data.write(
        dir.resolve("m.json"),
        text.replace("\"required\": [\"a\", \"b\"]", "\"required\": [\"a\"]")
            .replace("\"b\": { \"type\": \"string\" },", ""));

    Run run = run(model);

    assertThat(run.numbers()).isEqualTo("2/4 1/2");
    assertThat(run.groups()).containsExactly("ELEMENT_NOT_LOCATED 2", "MODEL_DIFFERS 1");
    assertThat(run.hints()).contains("\"place\":{\"file\":\"m.json\"}");
  }

  @Test
  void lineEndsSpacesAndTheOrderOfMembersDoNotMatter() throws IOException {
    Path model = model("m", "\"a\"");
    tables(Map.of("T", "('x', 1)"));
    describe(type("T", "m", "a"));
    String text = Files.readString(dir.resolve("m.json"), UTF_8);
    Data.write(
        dir.resolve("m.json"),
        text.replace("\"type\": \"object\",", "")
            .replace("\"$id\"", "\"type\":  \"object\", \"$id\"")
            .replace("\n", "\r\n"));
    assertThat(run(model).hints()).startsWith("\"hints\":[]");
  }

  @Test
  void aFileThatIsNoUsableModelGivesNoValue() {
    Path model = model("m", "\"a\"");
    tables(Map.of("T", "('x', 1)"));
    describe(type("T", "m", "a"));
    Map<ArtifactRef, byte[]> pinned = Completeness.pinned(model);
    ArtifactRef ref = pinned.keySet().iterator().next();
    ArtifactRef moved = new ArtifactRef("https://example.org/moved", ref.digest());

    List<Run> runs =
        List.of(
            // not handed over, no JSON, no model, another address
            Completeness.run(dir, output, Completeness.parameters(List.of(ref)), Map.of(), null),
            Completeness.run(dir, output, Map.of(ref, "{".getBytes(UTF_8))),
            Completeness.run(dir, output, Map.of(ref, "{}".getBytes(UTF_8))),
            Completeness.run(dir, output, Map.of(moved, pinned.get(ref))));

    assertThat(runs)
        .allSatisfy(run -> {
          assertThat(run.status()).isEqualTo(ExecutionStatus.INCONCLUSIVE);
          assertThat(run.value()).isNull();
          assertThat(run.limitations()).containsExactly("MODEL_UNUSABLE");
          assertThat(run.groups()).containsExactly("MODEL_UNUSABLE 1");
          assertThat(run.gaps()).contains("\"place\":{\"type\":\"https://example.org/m");
        });
  }

  @Test
  void parametersThatNameAModelTwiceOrHaveAnotherFormAreInvalid() {
    Path model = model("m", "\"a\"");
    ArtifactRef ref = Completeness.pinned(model).keySet().iterator().next();
    JsonObject none = new JsonObject(Map.of());
    JsonObject empty = Completeness.parameters(List.of());
    JsonObject text =
        new JsonObject(Map.of("models", new JsonArray(List.of(new JsonString("m.json")))));
    for (JsonObject parameters :
        List.of(Completeness.parameters(List.of(ref, ref)), none, empty, text)) {
      Run run = Completeness.run(dir, output, parameters, Map.of(), null);
      assertThat(run.status()).isEqualTo(ExecutionStatus.ERROR);
      assertThat(run.limitations()).containsExactly("PARAMETERS_INVALID");
      assertThat(run.evidence()).isEmpty();
    }
  }

  // ---- other input ---------------------------------------------------------------------------

  @Test
  void invalidInputAndConfigurationAreNamed() {
    Path model = model("m", "\"a\"");
    Map<ArtifactRef, byte[]> pinned = Completeness.pinned(model);
    Data.write(dir.resolve("a.gpkg"), "no database");
    describe(type("T", "m", "a"));
    assertThat(run(model).limitations()).containsExactly("DATASET_UNREADABLE");
    describe(type("T", "m", "x"));
    assertThat(run(model).limitations()).containsExactly("DESCRIPTION_INVALID");

    JsonObject wrong = (JsonObject) OffJson.parse("{\"maxGroups\":0}".getBytes(UTF_8)).value();
    Run run =
        Completeness.run(dir, output, Completeness.parameters(pinned.keySet()), pinned, wrong);
    assertThat(run.limitations()).containsExactly("CHECK_CONFIGURATION_INVALID");
  }
}
