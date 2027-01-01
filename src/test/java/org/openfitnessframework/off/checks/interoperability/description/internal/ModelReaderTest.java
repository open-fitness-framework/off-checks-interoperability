package org.openfitnessframework.off.checks.interoperability.description.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Model files and additions (PROJ-4 AC-11, AC-13 to AC-17, AC-27, EC-10). */
class ModelReaderTest {

  @TempDir Path dir;

  /** An addition with the given members. */
  private Element addition(String members) {
    String description =
        TestData.replace(
            TestData.FULL, "{ \"title\": \"Sponsor\", \"type\": \"string\" }", "{" + members + "}");
    return TestData.type(dir, description, TestData.MODEL).additions().get(0);
  }

  private Model model(String old, String with) {
    return TestData.type(dir, TestData.FULL, TestData.replace(TestData.MODEL, old, with))
        .model()
        .orElseThrow();
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      quoteCharacter = '`',
      value = {
        "GEOMETRY    | \"format\": \"geometry-any\"",
        "GEOMETRY    | \"format\": \"geometry-point\", \"x-ogc-role\": \"reference\"",
        "RELATION    | \"type\": \"string\", \"x-ogc-role\": \"reference\", \"enum\": [\"a\"]",
        "CODE        | \"type\": \"string\", \"oneOf\": [{\"const\": \"a\"}]",
        "CODE        | \"type\": \"number\", \"enum\": [1], \"x-ogc-unit\": \"m\"",
        "CODE        | \"type\": \"string\", \"x-ogc-codelistUri\": \"https://example.org/c\"",
        "MEASUREMENT | \"type\": \"number\", \"x-ogc-unit\": \"m\"",
        "MEASUREMENT | \"type\": \"integer\", \"x-ogc-unit\": \"a\", \"x-ogc-role\": \"primary-instant\"",
        "TIME        | \"type\": \"string\", \"format\": \"date\"",
        "TIME        | \"type\": \"string\", \"format\": \"date-time\"",
        "TIME        | \"type\": \"integer\", \"x-ogc-role\": \"primary-instant\"",
        "TIME        | \"type\": \"string\", \"x-ogc-role\": \"primary-interval-start\"",
        "TIME        | \"type\": \"string\", \"x-ogc-role\": \"primary-interval-end\"",
        "TEXT        | \"type\": \"string\", \"x-ogc-unit\": \"m\"",
        "TEXT        | \"type\": \"boolean\"",
        "TEXT        | \"type\": [\"null\", \"string\"]",
        "TEXT        | \"type\": \"string\", \"oneOf\": [{\"maxLength\": 3}, {\"pattern\": \"x\"}]",
        "UNNAMED     | \"type\": \"number\"",
        "UNNAMED     | \"type\": \"number\", \"x-ogc-unit\": \" \"",
        "UNNAMED     | \"type\": \"null\"",
        "UNNAMED     | \"type\": \"object\"",
        "UNNAMED     | \"type\": \"array\", \"items\": {\"type\": \"string\"}",
        "UNNAMED     | \"type\": \"array\", \"items\": false"
      })
  void theKindFollowsFromTheStandard(Kind kind, String members) {
    if (members.contains("\"null\"") && !members.contains("[")) {
      members = "\"type\": [\"null\"]";
    }
    assertThat(addition(members).kind()).isEqualTo(kind);
  }

  @Test
  void anIdentifierComesBeforeEveryOtherKind() {
    Element id =
        model("\"x-ogc-role\": \"id\"", "\"x-ogc-role\": \"id\", \"enum\": [\"a\"]")
            .elements()
            .get(0);

    assertThat(id.kind()).isEqualTo(Kind.IDENTIFIER);
    assertThat(id.required()).isTrue();
  }

  @Test
  void everyMemberIsRead() {
    Element element =
        addition(
            """
            "title": "T", "description": "D", "type": "number", "format": "double",
            "x-ogc-unit": "https://qudt.org/vocab/unit/M", "x-ogc-unitLang": "QUDT",
            "x-ogc-definition": "https://example.org/d", "x-ogc-nullValues": [-999, "none", 1.50],
            "x-ogc-collectionId": "c", "x-ogc-propertySeq": 3, "minimum": 0
            """);

    assertThat(element)
        .isEqualTo(
            new Element(
                List.of("SPONSOR"),
                Kind.MEASUREMENT,
                Optional.of("T"),
                Optional.of("D"),
                Optional.of("number"),
                Optional.of("double"),
                false,
                Optional.empty(),
                Optional.of("https://qudt.org/vocab/unit/M"),
                Optional.of("QUDT"),
                Optional.of("https://example.org/d"),
                Optional.empty(),
                Optional.empty(),
                List.of("-999", "none", "1.5"),
                Optional.of("c"),
                List.of()));
  }

  @Test
  void explainedListedAndReferredCodes() {
    List<Element> elements = model("\"Oak\"", "\"Oak\", \"description\": \"Quercus\"").elements();
    CodeList species = elements.get(2).codes().orElseThrow();
    CodeList state = elements.get(3).codes().orElseThrow();
    CodeList referred =
        addition("\"type\": \"string\", \"x-ogc-codelistUri\": \"https://example.org/c\"")
            .codes()
            .orElseThrow();

    assertThat(species.codes().get(0))
        .isEqualTo(
            new CodeList.Code(
                "https://example.org/trees/oak", Optional.of("Oak"), Optional.of("Quercus")));
    assertThat(species.vocabulary()).contains("https://example.org/trees");
    assertThat(species.codes()).allMatch(CodeList.Code::explained);
    assertThat(species.onlyReferred()).isFalse();
    assertThat(state.codes()).extracting(CodeList.Code::value).containsExactly("1", "2");
    assertThat(state.codes()).noneMatch(CodeList.Code::explained);
    assertThat(state.onlyReferred()).isFalse();
    assertThat(referred.codes()).isEmpty();
    assertThat(referred.onlyReferred()).isTrue();
  }

  @Test
  void codesInBothFormsAreOneListAndNullIsNoCode() {
    CodeList codes =
        addition(
                "\"type\": [\"integer\", \"null\"], \"enum\": [2.0, 1, null, true, 1e5000],"
                    + " \"oneOf\": [{\"const\": 1, \"description\": \"One\"}, {\"type\": \"null\"}]")
            .codes()
            .orElseThrow();

    assertThat(codes.codes())
        .extracting(CodeList.Code::value)
        .containsExactly("1", "2", "true", "1E+5000");
    assertThat(codes.codes())
        .extracting(CodeList.Code::explained)
        .containsExactly(true, false, false, false);
  }

  @Test
  void aNumberBeyondAnyRangeStaysAsWritten() {
    assertThat(
            addition("\"type\": \"number\", \"enum\": [1e99999999999]")
                .codes()
                .orElseThrow()
                .codes())
        .extracting(CodeList.Code::value)
        .containsExactly("1e99999999999");
  }

  @Test
  void nestedElementsOfObjectsAndOfLists() {
    Element element =
        addition(
            """
            "type": "array", "items": { "type": ["object"], "required": ["b"], "properties": {
              "a": { "type": "object", "properties": { "c": { "type": "string" } } },
              "b": { "type": "string" } } }
            """);

    assertThat(element.kind()).isEqualTo(Kind.UNNAMED);
    assertThat(element.container()).isEmpty();
    assertThat(element.parts()).extracting(Element::name).containsExactly("a", "b");
    assertThat(element.parts()).extracting(Element::required).containsExactly(false, true);
    Element c = element.parts().get(0).parts().get(0);
    assertThat(c.path()).containsExactly("SPONSOR", "a", "c");
    assertThat(c.container()).containsExactly("SPONSOR", "a");
  }

  @Test
  void otherKeywordsAreIgnored() {
    Model model =
        model(
            "\"title\": \"Tree\"",
            """
            "title": "Tree", "$comment": 1, "x-other": {"a": []}, "additionalProperties": false,
            "allOf": [{"required": ["id"]}], "default": {"$ref": "data"}, "examples": [{"$ref": 1}]
            """);

    assertThat(model.title()).contains("Tree");
    assertThat(model.elements()).hasSize(5);
  }

  @Test
  void aPropertyMayBeCalledLikeAReference() {
    Model model = model("\"place\":", "\"$ref\":");

    assertThat(model.elements().get(1).name()).isEqualTo("$ref");
  }

  @Test
  void aReferenceInAListIsNotAllowed() {
    String model =
        TestData.replace(
            TestData.MODEL,
            "\"type\": \"object\",\n      \"properties\": { \"street\": { \"title\": \"Street\", \"type\": \"string\" } }",
            "\"type\": \"array\", \"items\": { \"$ref\": \"street.json\" }");

    List<DescriptionError> errors = TestData.errors(TestData.full(dir, TestData.FULL, model));

    assertThat(errors).hasSize(1);
    assertThat(errors.get(0).code()).isEqualTo(ErrorCode.REFERENCE_NOT_ALLOWED);
    assertThat(errors.get(0).pointer()).contains("/properties/address/items/$ref");
  }

  @Test
  void onlyOneIdentifierInTheModelAndItsParts() {
    String model =
        TestData.replace(
            TestData.MODEL,
            "\"title\": \"Street\", \"type\": \"string\"",
            "\"title\": \"Street\", \"type\": \"string\", \"x-ogc-role\": \"id\"");

    assertThat(TestData.errors(TestData.full(dir, TestData.FULL, model)))
        .extracting(DescriptionError::pointer)
        .containsExactly(Optional.of("/properties/address/properties/street/x-ogc-role"));
  }

  private ObjectType withAdditions(String additions) {
    String description =
        TestData.replace(TestData.FULL, "\"SPONSOR\":", additions + ", \"SPONSOR\":");
    return TestData.type(dir, description, TestData.MODEL);
  }

  /** PROJ-6 AC-1, AC-2. */
  @Test
  void severalAdditionsMayBeIdentifiersBesideThatOfTheModel() {
    String longest = "\uD83C\uDF33".repeat(200);
    ObjectType type =
        withAdditions(
            """
            "N1": { "type": "string", "x-ogc-role": "id", "prefix": "%s" },
            "N2": { "type": "integer", "x-ogc-role": "id", "prefix": " " },
            "N3": { "type": "string", "x-ogc-role": "id" }
            """
                .formatted(longest));

    assertThat(type.additions())
        .filteredOn(a -> a.kind() == Kind.IDENTIFIER)
        .extracting(Element::prefix)
        .containsExactly(Optional.of(longest), Optional.of(" "), Optional.empty());
  }

  /** PROJ-6 AC-2. */
  @Test
  void theIdentifierOfTheModelHasItsPrefixBesideItsPlace() {
    String description =
        TestData.replace(
            TestData.FULL, "\"separator\": \"/\"", "\"separator\": \"/\", \"prefix\": \"p-\"");
    ObjectType type = TestData.type(dir, description, TestData.MODEL);

    assertThat(type.locations().get(List.of("id")))
        .extracting(Location::prefix)
        .isEqualTo(Optional.of("p-"));
    assertThat(type.locations().get(List.of("species")))
        .extracting(Location::prefix)
        .isEqualTo(Optional.empty());
  }

  /** PROJ-6 AC-2: a prefix has no meaning in a model file, like any other unknown member. */
  @Test
  void aPrefixInAModelIsIgnored() {
    String model =
        TestData.replace(
            TestData.MODEL, "\"title\": \"Id\"", "\"title\": \"Id\", \"prefix\": \"p\"");

    assertThat(TestData.errors(TestData.full(dir, TestData.FULL, model))).isEmpty();
  }

  @Test
  void theLanguageOfAModelMayDifferOrBeMissing() {
    assertThat(model("\"title\": \"Tree\"", "\"x-off-language\": \"de-AT\"").language())
        .contains("de-AT");
    assertThat(model("\"title\": \"Tree\"", "\"title\": \"Baum\"").language()).isEmpty();
  }

  @Test
  void aModelMayHaveNoProperties() {
    String description =
        TestData.replace(TestData.SMALLEST, "\"tree\"", "\"tree\", \"model\": \"tree.json\"");
    String model =
        """
        {"$schema": "https://json-schema.org/draft/2020-12/schema", "$id": "http://example.org/m",
         "type": "object"}
        """;

    assertThat(TestData.type(dir, description, model).model().orElseThrow().elements()).isEmpty();
  }
}
