package org.openfitnessframework.off.checks.interoperability.identifier;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.Data;
import org.openfitnessframework.off.core.model.ExecutionStatus;

/** Completeness and uniqueness of identifiers on small datasets (PROJ-6). */
class IdentifierChecksTest {

  private static final String NUMBER = "\"N\": { \"type\": \"integer\", \"x-ogc-role\": \"id\" }";

  @TempDir Path dir;

  /**
   * A description of tables in {@code a.gpkg}; each entry is the name and the rest of the entry.
   */
  private void describe(String... entries) {
    StringBuilder types = new StringBuilder();
    for (int i = 0; i < entries.length; i += 2) {
      types.append(i == 0 ? "" : ", ").append(Data.type("a.gpkg", entries[i], entries[i + 1]));
    }
    Data.description(dir, types.toString());
  }

  private static String additions(String... additions) {
    return ", \"additions\": { " + String.join(", ", additions) + " }";
  }

  private static String id(String name, String more) {
    return "\"" + name + "\": { \"type\": \"string\", \"x-ogc-role\": \"id\"" + more + " }";
  }

  private static String prefix(String prefix) {
    return ", \"prefix\": \"" + prefix + "\"";
  }

  /** Tables A and B with the columns N and M. */
  private void tables(String rowsA, String rowsB) {
    Data.geoPackage(
        dir.resolve("a.gpkg"),
        "CREATE TABLE A (fid INTEGER PRIMARY KEY, N, M)",
        "CREATE TABLE B (fid INTEGER PRIMARY KEY, N, M)",
        Data.listed("A"),
        Data.listed("B"),
        "INSERT INTO A VALUES " + rowsA,
        "INSERT INTO B VALUES " + rowsB);
  }

  @Test
  void theIdentifierOfTheModelIsTheMainOneIfItHasAPlace() {
    Data.model(dir, "\"key\": { \"type\": \"string\", \"x-ogc-role\": \"id\" }");
    tables("(1, 'x', 'p'), (2, 'x', 'q')", "(1, 'y', 'y')");
    String model = ", \"model\": \"m.json\"";

    describe(
        "A", additions(id("M", "")) + model + ", \"properties\": {\"key\": {\"from\": \"N\"}}");
    assertThat(Measured.uniqueness(dir).gaps())
        .containsExactly(
            "NOT_UNIQUE_IN_DATASET a.gpkg A key 1 =2", "NOT_UNIQUE_IN_DATASET a.gpkg A key 2 =2");

    // EC-7: without a place, the first addition is the main one
    for (String located : List.of("", ", \"properties\": {\"key\": {\"from\": \"\"}}")) {
      describe("A", model + located + additions(id("M", ""), id("N", "")));
      Measured result = Measured.uniqueness(dir);
      assertThat(result.gaps())
          .containsExactly(
              "NOT_UNIQUE_IN_TYPE a.gpkg A N 1 =2", "NOT_UNIQUE_IN_TYPE a.gpkg A N 2 =2");
      assertThat(result.details())
          .isEqualTo(
              Map.of(
                  "identifiers", "4",
                  "unique", "2",
                  "mainIdentifiers", "2",
                  "uniqueMainIdentifiers", "2"));
      assertThat(result.value()).isEqualTo("0.5");
    }
  }

  @Test
  void onlyObjectsWithAGeometryOrAnIdentifierCount() {
    Data.geoPackage(
        dir.resolve("a.gpkg"),
        "CREATE TABLE A (fid INTEGER PRIMARY KEY, N)",
        "CREATE TABLE G (fid INTEGER PRIMARY KEY, geom BLOB)",
        "CREATE TABLE C (fid INTEGER PRIMARY KEY, code TEXT)",
        "CREATE TABLE E (fid INTEGER PRIMARY KEY, geom BLOB)",
        Data.listed("A"),
        Data.listed("G"),
        Data.listed("C"),
        Data.listed("E"),
        "INSERT INTO gpkg_geometry_columns VALUES ('G', 'geom', 7), ('E', 'geom', 7)",
        "INSERT INTO A VALUES (1, 'a'), (2, NULL), (3, ' ')",
        // the geometries are empty, and still the objects are spatial
        "INSERT INTO G VALUES (1, NULL), (2, NULL), (3, NULL), (4, NULL)",
        "INSERT INTO C VALUES (1, 'x')");
    describe("A", additions(id("N", "")), "G", "", "C", "", "E", "");

    Measured result = Measured.completeness(dir);

    assertThat(result.status()).isEqualTo(ExecutionStatus.COMPLETED);
    assertThat(result.details()).isEqualTo(Map.of("objects", "7", "withIdentifier", "1"));
    assertThat(result.value()).isEqualTo("0.142857142857");
    assertThat(result.counts()).isEqualTo("7/1/0");
    assertThat(result.gaps())
        .containsExactly(
            "IDENTIFIER_NOT_DESCRIBED a.gpkg G =4",
            "IDENTIFIER_EMPTY a.gpkg A N 2",
            "IDENTIFIER_EMPTY a.gpkg A N 3");
  }

  @Test
  void aGeometryThatTheDescriptionExplainsIsOne() {
    tables("(1, NULL, NULL)", "(1, NULL, NULL)");
    describe(
        "A",
        additions("\"M\": { \"format\": \"geometry-point\" }"),
        "B",
        additions("\"M\": { \"type\": \"string\" }"));

    assertThat(Measured.completeness(dir).gaps())
        .containsExactly("IDENTIFIER_NOT_DESCRIBED a.gpkg A =1");
  }

  @Test
  void theSameInGml() {
    String gml = ", \"additions\": { \"t:n\": { \"type\": \"string\", \"x-ogc-role\": \"id\" } }";
    Data.description(
        dir,
        Data.type("a.gml", "t:T", gml)
            + ","
            + Data.type("a.gml", "t:G", "")
            + ","
            + Data.type("a.gml", "t:C", ""));
    Data.gml(
        dir.resolve("a.gml"),
        "<t:T gml:id='o1'><t:n> A </t:n><t:n>B</t:n></t:T>",
        "<t:T gml:id='o2'><t:n nilReason='unknown'/></t:T>",
        "<t:T gml:id='o3'/>",
        "<t:T gml:id='o4'><t:n>B</t:n><t:n>B</t:n></t:T>",
        "<t:T gml:id='o5'><t:n>b</t:n></t:T>",
        "<t:G gml:id='g1'><t:geom><gml:Point/></t:geom></t:G>",
        "<t:C gml:id='c1'><t:code>1</t:code></t:C>");

    Measured completeness = Measured.completeness(dir);
    assertThat(completeness.details()).isEqualTo(Map.of("objects", "6", "withIdentifier", "3"));
    assertThat(completeness.gaps())
        .containsExactly(
            "IDENTIFIER_NOT_DESCRIBED a.gml t:G =1",
            "IDENTIFIER_EMPTY_WITH_REASON a.gml t:T t:n o2",
            "IDENTIFIER_EMPTY a.gml t:T t:n o3");
    // a repeated identifier counts once, and never conflicts with itself
    Measured uniqueness = Measured.uniqueness(dir);
    assertThat(uniqueness.counts()).isEqualTo("3/1/0");
    assertThat(uniqueness.gaps())
        .containsExactly(
            "NOT_UNIQUE_IN_DATASET a.gml t:T t:n o1 =2",
            "NOT_UNIQUE_IN_DATASET a.gml t:T t:n o4 =2");
  }

  @Test
  void numbersFromOneAreUniqueOnlyWithAPrefix() {
    tables("(1, 1, 'a'), (2, 2, 'b')", "(1, 1, 'a'), (2, 3, 'b')");
    describe("A", additions(NUMBER), "B", additions(NUMBER));

    Measured without = Measured.uniqueness(dir);
    assertThat(without.value()).isEqualTo("0.5");
    assertThat(without.gaps())
        .containsExactly(
            "NOT_UNIQUE_IN_DATASET a.gpkg A N 1 =2", "NOT_UNIQUE_IN_DATASET a.gpkg B N 1 =2");

    describe("A", additions(id("N", prefix("a/"))), "B", additions(id("N", prefix("b/"))));
    Measured with = Measured.uniqueness(dir);
    assertThat(with.value()).isEqualTo("1");
    assertThat(with.gaps()).isEmpty();
  }

  @Test
  void prefixAndValueAreComparedTogether() {
    // EC-6, and AC-9: spaces around do not count, upper and lower case does
    tables("(1, ' /1 ', NULL), (2, '/A1', NULL)", "(1, '1', NULL), (2, 'a1', NULL)");
    describe("A", additions(id("N", prefix(" a"))), "B", additions(id("N", prefix("a/"))));

    assertThat(Measured.uniqueness(dir).gaps())
        .containsExactly(
            "NOT_UNIQUE_IN_DATASET a.gpkg A N 1 =2", "NOT_UNIQUE_IN_DATASET a.gpkg B N 1 =2");
  }

  @Test
  void threeObjectsWithTheSameIdentifierAreThreeGaps() {
    tables("(1, 'x', NULL), (2, 'x', NULL)", "(1, 'x', NULL), (2, 'y', NULL)");
    describe("A", additions(id("N", "")), "B", additions(id("N", "")));

    Measured result = Measured.uniqueness(dir);
    assertThat(result.gaps())
        .containsExactly(
            "NOT_UNIQUE_IN_DATASET a.gpkg A N 1 =3",
            "NOT_UNIQUE_IN_DATASET a.gpkg A N 2 =3",
            "NOT_UNIQUE_IN_DATASET a.gpkg B N 1 =3");
    assertThat(result.value()).isEqualTo("0.25");
  }

  @Test
  void furtherIdentifiersAreComparedOnlyWithinTheirType() {
    // EC-5: main 1 of A is also the further identifier of an object of A and of B
    tables("(1, '1', '7'), (2, '2', '1')", "(1, '3', '7'), (2, '4', '1')");
    String both = additions(id("N", ""), id("M", ""));
    describe("A", both, "B", both);

    Measured result = Measured.uniqueness(dir);
    assertThat(result.gaps()).isEmpty();
    assertThat(result.counts()).isEqualTo("8/8/0");
    assertThat(result.details()).containsEntry("mainIdentifiers", "4");
  }

  @Test
  void twoFilesWithTheSameTypeShareTheMainIdentifiersOnly() {
    // EC-2
    String id = additions(id("N", ""), id("M", ""));
    Data.description(dir, Data.type("a.gpkg", "A", id) + "," + Data.type("b.gpkg", "A", id));
    tables("(1, 'x', 'm')", "(1, NULL, NULL)");
    Data.geoPackage(
        dir.resolve("b.gpkg"),
        "CREATE TABLE A (fid INTEGER PRIMARY KEY, N, M)",
        Data.listed("A"),
        "INSERT INTO A VALUES (5, 'x', 'm')");

    assertThat(Measured.uniqueness(dir).gaps())
        .containsExactly(
            "NOT_UNIQUE_IN_DATASET a.gpkg A N 1 =2", "NOT_UNIQUE_IN_DATASET b.gpkg A N 5 =2");
  }

  @Test
  void aComposedIdentifierWithAnEmptyFieldIsEmpty() {
    // EC-4
    Data.model(dir, "\"key\": { \"type\": \"string\", \"x-ogc-role\": \"id\" }");
    tables("(1, 'x', NULL), (2, 'x', 'y')", "(1, NULL, NULL)");
    describe(
        "A",
        ", \"model\": \"m.json\", \"properties\": {\"key\": {\"from\": [\"N\", \"M\"], \"separator\":"
            + " \"/\", \"prefix\": \"p\"}}");

    assertThat(Measured.completeness(dir).gaps())
        .containsExactly("IDENTIFIER_EMPTY a.gpkg A key 1");
    assertThat(Measured.uniqueness(dir).counts()).isEqualTo("1/1/0");
  }

  @Test
  void aLinkedIdentifierHasItsPrefixToo() {
    Data.model(dir, "\"key\": { \"type\": \"string\", \"x-ogc-role\": \"id\" }");
    tables("(1, NULL, NULL), (2, NULL, NULL), (3, NULL, NULL)", "(1, 'x', 1), (2, 'y', 2)");
    describe(
        "A",
        ", \"model\": \"m.json\", \"properties\": {\"key\": {\"from\": \"N\", \"prefix\": \"p\","
            + " \"linked\": {\"file\": \"a.gpkg\", \"source\": \"B\", \"via\": \"M\"}}}",
        "B",
        additions(id("fid", prefix("p"))));

    assertThat(Measured.completeness(dir).gaps())
        .containsExactly("IDENTIFIER_EMPTY a.gpkg A key 3");
    Measured result = Measured.uniqueness(dir);
    assertThat(result.counts()).isEqualTo("4/4/0");
    assertThat(result.hints()).isEmpty();
  }

  @Test
  void aRowNumberAsMainIdentifierIsAHint() {
    tables("(1, 'x', NULL)", "(7, 'y', NULL)");
    describe("A", additions(id("fid", "")), "B", additions(id("N", ""), id("fid", "")));
    Measured result = Measured.uniqueness(dir);
    assertThat(result.value()).isEqualTo("1");
    assertThat(result.hints()).containsExactly("IDENTIFIER_IS_ROW_NUMBER a.gpkg A fid");

    describe("A", additions(id("fid", prefix("a"))), "B", "");
    assertThat(Measured.uniqueness(dir).hints()).isEmpty();
  }

  @Test
  void aKeyColumnWithTextsIsNoRowNumber() {
    Data.geoPackage(
        dir.resolve("a.gpkg"),
        "CREATE TABLE A (k TEXT PRIMARY KEY)",
        Data.listed("A"),
        "INSERT INTO A VALUES ('x')");
    describe("A", additions(id("k", "")));

    assertThat(Measured.uniqueness(dir).hints()).isEmpty();
  }

  @Test
  void nothingToMeasureGivesNoValue() {
    tables("(1, NULL, NULL)", "(1, NULL, NULL)");
    describe("A", "", "B", "");
    for (Measured result : List.of(Measured.completeness(dir), Measured.uniqueness(dir))) {
      assertThat(result.status()).isEqualTo(ExecutionStatus.INAPPLICABLE);
      assertThat(result.value()).isNull();
      assertThat(result.limitations()).containsExactly("NOTHING_TO_ASSESS");
      assertThat(result.counts()).isEqualTo("0/0/0");
      assertThat(result.details().values()).containsOnly("0");
    }

    // an identifier that is always empty counts for completeness only
    describe("A", additions(id("N", "")));
    assertThat(Measured.completeness(dir).value()).isEqualTo("0");
    assertThat(Measured.uniqueness(dir).limitations()).containsExactly("NOTHING_TO_ASSESS");
  }

  @Test
  void severalDatasetsAreMeasuredEachOnItsOwn() throws Exception {
    Path root = dir;
    for (String name : List.of("one", "two")) {
      dir = Files.createDirectory(root.resolve(name));
      tables("(1, 'x', NULL), (2, NULL, NULL)", "(1, NULL, NULL)");
      describe("A", additions(id("N", "")));
    }

    assertThat(Measured.completeness(root).counts()).isEqualTo("4/2/0");
    assertThat(Measured.completeness(root).gaps())
        .containsExactly("IDENTIFIER_EMPTY one/a.gpkg A N 2", "IDENTIFIER_EMPTY two/a.gpkg A N 2");
    assertThat(Measured.uniqueness(root).counts()).isEqualTo("2/2/0");
  }

  @Test
  void whatCannotBeComparedIsNotAssessable() {
    tables("(1, x'0102', NULL), (2, 'y', NULL), (3, 'z', NULL), (4, 'z', NULL)", "(1, 1, 1)");
    describe("A", additions(id("N", "")));

    assertThat(Measured.completeness(dir).value()).isEqualTo("1");
    Measured result = Measured.uniqueness(dir);
    assertThat(result.counts()).isEqualTo("4/1/1");
    assertThat(result.value()).isEqualTo("0.25");
    // only two values may be compared
    assertThat(Measured.of(new IdentifierUniquenessCheck(2), dir).counts()).isEqualTo("4/2/2");
  }

  @Test
  void twoNamesForTheSameTypeCountTheSameValues() {
    Data.write(
        dir.resolve("dataset-description.json"),
        """
        { "format": "https://open-fitness-framework.org/formats/dataset-description/0.1",
          "title": "Test", "language": "en", "namespaces": { "t": "urn:t", "u": "urn:t" },
          "objectTypes": [
            { "file": "a.gml", "source": "t:T",
              "additions": { "t:n": { "type": "string", "x-ogc-role": "id" } } },
            { "file": "a.gml", "source": "u:T",
              "additions": { "u:m": { "type": "string", "x-ogc-role": "id" } } } ] }
        """);
    Data.gml(dir.resolve("a.gml"), "<t:T gml:id='o1'><t:n>1</t:n><t:m>2</t:m></t:T>");

    assertThat(Measured.completeness(dir).counts()).isEqualTo("2/2/0");
    assertThat(Measured.uniqueness(dir).counts()).isEqualTo("2/2/0");
  }

  @Test
  void theDefinitionsNameNoDataModel() throws Exception {
    for (IdentifierCheck check :
        List.of(new IdentifierCompletenessCheck(), new IdentifierUniquenessCheck())) {
      try (var document =
          Objects.requireNonNull(check.openDefinition(check.definitions().iterator().next()))) {
        assertThat(new String(document.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8))
            .doesNotContainIgnoringCase("inspire")
            .contains("INPUT:", "WHAT COUNTS:", "VALUE:", "EVIDENCE:", "NOT SAID:")
            .contains("NOTHING_TO_ASSESS");
      }
      assertThat(
              check.openDefinition(
                  org.openfitnessframework.off.checks.interoperability.plugin.SamplePlugin
                      .definition("all-located")))
          .isNull();
    }
  }
}
