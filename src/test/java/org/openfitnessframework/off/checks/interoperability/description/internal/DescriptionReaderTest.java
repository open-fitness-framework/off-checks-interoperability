package org.openfitnessframework.off.checks.interoperability.description.internal;

import static java.nio.charset.StandardCharsets.UTF_16LE;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.openfitnessframework.off.engine.spi.CheckContext;

/** Finding descriptions, and the view of a valid one (PROJ-4 AC-1 to AC-12, AC-18 to AC-20). */
class DescriptionReaderTest {

  private static final String NAME = DescriptionReader.FILE_NAME;

  @TempDir Path dir;

  private CheckContext snapshot(Map<String, String> files) {
    return TestData.snapshot(dir, files);
  }

  private ObjectType type(String old, String with) {
    return TestData.type(dir, TestData.replace(TestData.FULL, old, with), TestData.MODEL);
  }

  private static Location at(ObjectType type, String... path) {
    return java.util.Objects.requireNonNull(type.locations().get(List.of(path)));
  }

  // ---- finding ------------------------------------------------------------------------------

  @Test
  void everyFolderWithADescriptionIsADataset() {
    List<Dataset> datasets =
        TestData.datasets(
            snapshot(
                Map.of(
                    "b/" + NAME,
                    TestData.SMALLEST,
                    "b/a.gpkg",
                    "",
                    "a/x/" + NAME,
                    TestData.SMALLEST,
                    "a/x/a.gpkg",
                    "",
                    "a/other.txt",
                    "")));

    assertThat(datasets).extracting(Dataset::path).containsExactly("a/x", "b");
    assertThat(datasets.get(0).objectTypes().get(0).file()).isEqualTo("a/x/a.gpkg");
  }

  @Test
  void theTopFolderIsADot() {
    List<Dataset> datasets =
        TestData.datasets(snapshot(Map.of(NAME, TestData.SMALLEST, "a.gpkg", "")));

    assertThat(datasets).extracting(Dataset::path).containsExactly(".");
  }

  @Test
  void withoutADescriptionItIsMissing() {
    DescriptionError error = TestData.errors(snapshot(Map.of("a.gpkg", ""))).get(0);

    assertThat(error.code()).isEqualTo(ErrorCode.DESCRIPTION_MISSING);
    assertThat(error.file()).isEqualTo(NAME);
    assertThat(error.pointer()).contains("");
    assertThat(error.line()).isEmpty();
    assertThat(error.column()).isEmpty();
  }

  @Test
  void aSingleFileHasNoDescriptionWhateverItsName() {
    Path file = dir.resolve(NAME);
    TestData.write(file, TestData.SMALLEST.getBytes(UTF_8));

    List<DescriptionError> errors = TestData.errors(TestData.context(file, List.of()));

    assertThat(errors)
        .extracting(DescriptionError::code)
        .containsExactly(ErrorCode.DESCRIPTION_MISSING);
    assertThat(errors.get(0).message()).contains("not a single file");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "Dataset-Description.json",
        "dataset_description.json",
        "datasetdescription.JSON",
        "dataset-descripton.json",
        "dataset-description.json5"
      })
  void aSimilarNameIsNamed(String name) {
    List<DescriptionError> errors =
        TestData.errors(snapshot(Map.of("x/" + name, TestData.SMALLEST, "x/a.gpkg", "")));

    assertThat(errors).hasSize(1);
    assertThat(errors.get(0).code()).isEqualTo(ErrorCode.DESCRIPTION_MISSING);
    assertThat(errors.get(0).file()).isEqualTo("x/" + NAME);
    assertThat(errors.get(0).message()).contains("x/" + name);
  }

  @Test
  void otherNamesAreNotSimilarAndBesideADescriptionNoErrorAtAll() {
    assertThat(TestData.errors(snapshot(Map.of("description.json", ""))).get(0).message())
        .doesNotContain("similar");
    assertThat(
            TestData.datasets(
                snapshot(
                    Map.of(
                        NAME, TestData.SMALLEST, "a.gpkg", "", "Dataset-Description.json", "{"))))
        .hasSize(1);
  }

  @Test
  void aDatasetInsideAnotherNamesBoth() {
    List<DescriptionError> errors =
        TestData.errors(
            snapshot(
                Map.of(
                    "a/" + NAME,
                    TestData.SMALLEST,
                    "a/a.gpkg",
                    "",
                    "a/b/c/" + NAME,
                    TestData.SMALLEST,
                    "a/b/c/a.gpkg",
                    "")));

    assertThat(errors).hasSize(1);
    assertThat(errors.get(0).code()).isEqualTo(ErrorCode.DESCRIPTION_NESTED);
    assertThat(errors.get(0).file()).isEqualTo("a/b/c/" + NAME);
    assertThat(errors.get(0).message()).contains("a/b/c lies inside the dataset a.");
  }

  @Test
  void onlyFilesOfTheSnapshotAreOpened() {
    TestData.write(dir.resolve("tree.json"), TestData.MODEL.getBytes(UTF_8));

    List<DescriptionError> errors =
        TestData.errors(snapshot(Map.of(NAME, TestData.FULL, "a.gpkg", "")));

    assertThat(errors).extracting(DescriptionError::code).containsExactly(ErrorCode.FILE_NOT_FOUND);
    assertThat(errors.get(0).message()).contains("tree.json");
  }

  @Test
  void aFileThatCannotBeReadFromTheDiskLetsTheCheckFail() {
    assertThatThrownBy(() -> DescriptionReader.read(TestData.context(dir, List.of(NAME))))
        .isInstanceOf(IOException.class);
  }

  // ---- text ---------------------------------------------------------------------------------

  @Test
  void aByteOrderMarkAndWindowsLineEndsAreAccepted() {
    for (String text :
        List.of("\uFEFF" + TestData.SMALLEST, TestData.SMALLEST.replace("\n", "\r\n"))) {
      assertThat(TestData.datasets(snapshot(Map.of(NAME, text, "a.gpkg", "")))).hasSize(1);
    }
  }

  @Test
  void anotherEncodingIsAnError() {
    String text = TestData.SMALLEST.replace("Trees", "Bäume");
    for (byte[] bytes :
        List.of(
            text.getBytes(StandardCharsets.ISO_8859_1),
            text.getBytes(StandardCharsets.UTF_16),
            text.getBytes(UTF_16LE))) {
      TestData.write(dir.resolve(NAME), bytes);
      List<DescriptionError> errors =
          TestData.errors(TestData.context(dir, List.of(NAME, "a.gpkg")));
      assertThat(errors)
          .extracting(DescriptionError::code)
          .containsExactly(ErrorCode.ENCODING_INVALID);
      assertThat(errors.get(0).line()).isPresent();
    }
  }

  @Test
  void aTextThatIsNoObjectIsAnError() {
    for (String text : List.of("[]", "1", "null")) {
      assertThat(TestData.errors(snapshot(Map.of(NAME, text))))
          .extracting(DescriptionError::code)
          .containsExactly(ErrorCode.VALUE_INVALID);
      assertThat(TestData.errors(TestData.full(dir, TestData.FULL, text)))
          .extracting(DescriptionError::code)
          .containsExactly(ErrorCode.MODEL_INVALID);
    }
    assertThat(TestData.errors(snapshot(Map.of(NAME, ""))))
        .extracting(DescriptionError::code)
        .containsExactly(ErrorCode.SYNTAX_INVALID);
  }

  // ---- all errors ---------------------------------------------------------------------------

  @Test
  void allErrorsOfAllFilesComeInTheOrderOfFilesAndPlaces() {
    String description = TestData.replace(TestData.FULL, "\"Trees\"", "1");
    description = TestData.replace(description, "\"language\": \"en\",", "");
    description = TestData.replace(description, "\"SP\"", "{}");
    description = TestData.replace(description, "address/street", "address/road");
    String model = TestData.replace(TestData.MODEL, "\"geometry-point\"", "1");
    Map<String, String> files = new LinkedHashMap<>();
    files.put("z/" + NAME, description);
    files.put("z/tree.json", model);
    files.put("z/a.gpkg", "");
    files.put("b/" + NAME, "{");

    assertThat(TestData.errors(snapshot(files)))
        .extracting(e -> e.file() + "#" + e.pointer().orElse("text"))
        .containsExactly(
            "b/" + NAME + "#text",
            "z/" + NAME + "#",
            "z/" + NAME + "#/title",
            "z/" + NAME + "#/objectTypes/0/properties/species/from",
            "z/" + NAME + "#/objectTypes/0/properties/address~1road",
            "z/tree.json#/properties/place",
            "z/tree.json#/properties/place/format");
  }

  @Test
  void theFirstHundredErrorsAreReported() {
    StringBuilder members = new StringBuilder();
    for (int i = 0; i < 12_000; i++) {
      members.append("\"m").append(i).append("\": 0, ");
    }
    String many = TestData.replace(TestData.SMALLEST, "\"format\"", members + "\"format\"");

    InvalidDescription result =
        (InvalidDescription) TestData.read(snapshot(Map.of(NAME, many, "a.gpkg", "")));

    assertThat(result.more()).isTrue();
    assertThat(result.errors()).hasSize(100);
    assertThat(result.errors().get(0).pointer()).contains("/m0");
    assertThat(result.errors().get(99).pointer()).contains("/m99");
  }

  @Test
  void anErrorInAModelCausesNoOtherErrorAboutTheSameProperty() {
    String broken =
        TestData.replace(
            TestData.MODEL, "\"type\": \"object\",\n      \"properties\"", "\"properties\"");
    broken = TestData.replace(broken, "\"enum\": [1, 2]", "\"enum\": {}");

    assertThat(TestData.errors(TestData.full(dir, TestData.FULL, broken)))
        .extracting(DescriptionError::pointer)
        .containsExactly(Optional.of("/properties/state/enum"), Optional.of("/properties/address"));
  }

  @Test
  void aModelWithoutReadablePropertiesCausesNoUnknownOnes() {
    String model =
        """
        {"$schema": "https://json-schema.org/draft/2020-12/schema", "$id": "https://example.org/m",
         "type": "object", "properties": []}
        """;

    assertThat(TestData.errors(TestData.full(dir, TestData.FULL, model)))
        .extracting(DescriptionError::pointer)
        .containsExactly(Optional.of("/properties"));
  }

  // ---- the view -----------------------------------------------------------------------------

  @Test
  void theSmallestDescriptionIsValidAndEverythingElseIsMissing() {
    Dataset dataset =
        TestData.datasets(snapshot(Map.of(NAME, TestData.SMALLEST, "a.gpkg", ""))).get(0);

    assertThat(dataset.title()).contains("Trees");
    assertThat(dataset.language()).isEqualTo("en");
    assertThat(dataset.crs()).isEmpty();
    assertThat(dataset.namespaces()).isEmpty();
    ObjectType type = dataset.objectTypes().get(0);
    assertThat(type.source()).isEqualTo("tree");
    assertThat(type.model()).isEmpty();
    assertThat(type.modelFile()).isEmpty();
    assertThat(type.title()).isEmpty();
    assertThat(type.description()).isEmpty();
    assertThat(type.additions()).isEmpty();
    assertThat(type.withoutLocation()).isEmpty();
  }

  @Test
  void theFullDescriptionIsOffered() {
    Dataset dataset = TestData.datasets(TestData.full(dir, TestData.FULL, TestData.MODEL)).get(0);
    ObjectType type = dataset.objectTypes().get(0);

    assertThat(dataset.crs()).contains("http://www.opengis.net/def/crs/EPSG/0/25832");
    assertThat(dataset.namespaces()).containsExactly(Map.entry("t", "https://example.org/t"));
    assertThat(type.modelFile()).contains("tree.json");
    assertThat(type.title()).contains("Tree");
    assertThat(at(type, "id").from()).containsExactly("A", "B");
    assertThat(at(type, "id").separator()).contains("/");
    assertThat(at(type, "state").linked())
        .contains(new Location.Linked("a.gpkg", "visit", List.of("TREE"), Optional.empty()));
    assertThat(at(type, "state").codes())
        .containsExactly(Map.entry("good", Optional.of("1")), Map.entry("bad", Optional.of("2")));
    assertThat(at(type, "species").codes())
        .containsExactly(
            Map.entry("QX7", Optional.of("https://example.org/trees/oak")),
            Map.entry("QX8", Optional.empty()));
    assertThat(at(type, "species").codesWithoutTarget()).containsExactly("QX8");
    assertThat(at(type, "address", "street").from()).containsExactly("STREET");
    assertThat(type.additions()).extracting(Element::name).containsExactly("SPONSOR");
  }

  @Test
  void whatIsNotLocatedIsMissingButNestedElementsAreNot() {
    ObjectType type = type(", \"codes\": { \"QX7\": \"oak\", \"QX8\": \"\" }", "");

    assertThat(type.withoutLocation())
        .extracting(Element::name)
        .containsExactly("place", "address");

    ObjectType notFilled = type("\"STREET\"", "\"\"");
    Element street = notFilled.model().orElseThrow().elements().get(4).parts().get(0);
    assertThat(notFilled.location(street)).isEmpty();
  }

  @Test
  void blankExplanationsAreMissing() {
    String description = TestData.replace(TestData.FULL, "\"Sponsor\"", "\" \\t\\u00a0\"");
    ObjectType type =
        TestData.type(dir, description, TestData.replace(TestData.MODEL, "\"Tree\"", "\"\""));

    assertThat(type.title()).isEmpty();
    assertThat(type.additions().get(0).title()).isEmpty();
  }

  @Test
  void theDescriptionExplainsAnObjectTypeOnlyIfTheModelDoesNot() {
    ObjectType type =
        type(
            "\"source\": \"tree\",",
            "\"source\": \"tree\", \"title\": \"T\", \"description\": \"D\",");

    assertThat(type.title()).contains("Tree");
    assertThat(type.description()).contains("D");
  }

  @Test
  void aNestedPathAndAnExactNameWithASlash() {
    String model =
        TestData.replace(
            TestData.MODEL,
            "\"state\"",
            "\"address/street\": { \"title\": \"Exact\", \"type\": \"string\" }, \"state\"");
    ObjectType type = TestData.type(dir, TestData.FULL, model);

    assertThat(at(type, "address/street").from()).containsExactly("STREET");
    assertThat(type.locations()).doesNotContainKey(List.of("address", "street"));
  }

  @Test
  void codesAsFullAddressAsPartOfItAndAsNumbers() {
    ObjectType full = type("\"oak\"", "\"https://example.org/trees/oak\"");
    assertThat(at(full, "species").codes().get("QX7"))
        .isEqualTo(Optional.of("https://example.org/trees/oak"));

    ObjectType same = type("\"QX8\": \"\"", "\"QX8\": \"oak\"");
    assertThat(at(same, "species").codesWithoutTarget()).isEmpty();

    ObjectType number = type("\"good\": 1", "\"1\": 1.0");
    assertThat(at(number, "state").codes()).containsEntry("1", Optional.of("1"));
  }

  @Test
  void shortCodesOfTheModelAreFoundByTheirFullAddress() {
    String model =
        TestData.MODEL.replace("\"const\": \"https://example.org/trees/", "\"const\": \"");
    String description =
        TestData.replace(TestData.FULL, "\"oak\"", "\"https://example.org/trees/oak\"");

    assertThat(at(TestData.type(dir, description, model), "species").codes())
        .containsEntry("QX7", Optional.of("oak"));
  }

  @Test
  void codesThatTheModelOnlyRefersToAreNotChecked() {
    String model =
        TestData.replace(
            TestData.MODEL,
            "{ \"type\": \"integer\", \"enum\": [1, 2] }",
            "{ \"type\": \"string\", \"x-ogc-codelistUri\": \"https://example.org/states/\" }");
    String description = TestData.replace(TestData.FULL, "\"good\": 1", "\"good\": \"fine\"");
    description = TestData.replace(description, "\"bad\": \"2\"", "\"bad\": \"urn:x:bad\"");

    ObjectType type = TestData.type(dir, description, model);

    assertThat(at(type, "state").codes())
        .containsExactly(
            Map.entry("good", Optional.of("https://example.org/states/fine")),
            Map.entry("bad", Optional.of("urn:x:bad")));
  }

  @Test
  void theSameElementForTwoPropertiesAndTheSameModelForTwoSourcesAreAllowed() {
    String description = TestData.replace(TestData.FULL, "\"STREET\"", "\"SP\"");
    description =
        TestData.replace(
            description,
            "\"objectTypes\": [",
            "\"objectTypes\": [ {\"file\": \"a.gpkg\", \"source\": \"old\", \"model\": \"tree.json\"},");

    List<ObjectType> types =
        TestData.datasets(TestData.full(dir, description, TestData.MODEL)).get(0).objectTypes();

    assertThat(types).hasSize(2);
    assertThat(types.get(0).model()).isEqualTo(types.get(1).model());
  }

  @Test
  void anElementOfALinkedObjectTypeIsTheSameElementThere() {
    String description =
        TestData.replace(
            TestData.FULL,
            "\"objectTypes\": [",
            "\"objectTypes\": [ {\"file\": \"a.gpkg\", \"source\": \"visit\","
                + " \"additions\": {\"ST\": {\"type\": \"string\"}, \"SP\": {\"type\": \"string\"}}},");

    List<DescriptionError> errors =
        TestData.errors(TestData.full(dir, description, TestData.MODEL));

    assertThat(errors).hasSize(1);
    assertThat(errors.get(0).code()).isEqualTo(ErrorCode.ELEMENT_DUPLICATE);
    assertThat(errors.get(0).pointer()).contains("/objectTypes/0/additions/ST");
    assertThat(errors.get(0).message()).contains("/objectTypes/1/properties/state/from");
  }

  @Test
  void namesAreKeptExactly() {
    String name = " Höhe / m·2 ";
    ObjectType type =
        TestData.type(
            dir,
            TestData.FULL.replace("\"SP\"", "\"" + name + "\"").replace("SPONSOR", name + "x"),
            TestData.MODEL);

    assertThat(at(type, "species").from()).containsExactly(name);
    assertThat(type.additions().get(0).path()).containsExactly(name + "x");
  }

  @Test
  void aModelThatNoObjectTypeUsesIsIgnored() {
    Map<String, String> files = Map.of(NAME, TestData.SMALLEST, "a.gpkg", "", "tree.json", "{");

    assertThat(TestData.errors(snapshot(files))).isEmpty();
  }
}
