package org.openfitnessframework.off.checks.interoperability.documentation.internal;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.Data;
import org.openfitnessframework.off.checks.interoperability.documentation.CodeDocumentationCheck;
import org.openfitnessframework.off.checks.interoperability.documentation.ElementDocumentationCheck;
import org.openfitnessframework.off.checks.interoperability.documentation.KeyElementDocumentationCheck;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.JsonString;
import org.openfitnessframework.off.core.json.OffJson;
import org.openfitnessframework.off.core.model.ArtifactRef;
import org.openfitnessframework.off.core.model.AssertionDefinition;
import org.openfitnessframework.off.core.model.ExecutionStatus;
import org.openfitnessframework.off.engine.spi.CheckContext;
import org.openfitnessframework.off.engine.spi.CheckResult;

/** What counts, what is key, what is explained, and what the evidence says (PROJ-8). */
class DocumentationTest {

  private static final DocumentationCheck KEY = new KeyElementDocumentationCheck();
  private static final DocumentationCheck ALL = new ElementDocumentationCheck();
  private static final DocumentationCheck CODES = new CodeDocumentationCheck();

  /** An explanation that always says more than a name. */
  private static final String TEXT = "\"description\": \"Says what this is for.\", ";

  private static final String STRING = TEXT + "\"type\": \"string\"";

  /** The title and description of an object type. */
  private static final String TYPE = ", \"title\": \"Thing\", \"description\": \"Any thing.\"";

  @TempDir Path root;
  private Path dir;
  private Path output;

  @BeforeEach
  void folders() throws IOException {
    dir = Files.createDirectory(root.resolve("data"));
    output = Files.createDirectory(root.resolve("output"));
  }

  /** What a run gives; the evidence is without spaces outside of texts. */
  private record Run(
      ExecutionStatus status,
      @Nullable String value,
      JsonObject details,
      List<String> limitations,
      String evidence) {

    String detail(String name) {
      return ((JsonString) Objects.requireNonNull(details.members().get(name))).value();
    }

    /** The two numbers of key elements, then those of all elements. */
    String elements() {
      return detail("explainedKeyElements")
          + "/"
          + detail("keyElements")
          + " "
          + detail("explainedElements")
          + "/"
          + detail("elements");
    }

    String codes() {
      return detail("explainedCodes")
          + "/"
          + detail("codes")
          + " "
          + detail("objectsWithExplainedCode")
          + "+"
          + detail("objectsWithoutExplainedCode");
    }

    private String part(String from, String to) {
      return evidence.substring(evidence.indexOf(from), evidence.indexOf(to));
    }

    String gaps() {
      return part("\"gaps\":", "\"gapsOmitted\":");
    }

    String hints() {
      return part("\"hints\":", "\"hintsOmitted\":");
    }

    long count(String code) {
      return Pattern.compile("\"code\":\"" + code + "\",\"message\":\"[^\"]*\",\"count\":(\\d+)")
          .matcher(evidence)
          .results()
          .mapToLong(m -> Long.parseLong(m.group(1)))
          .sum();
    }
  }

  private Run run(DocumentationCheck check) {
    return run(check, null);
  }

  private Run run(DocumentationCheck check, @Nullable String configuration) {
    CheckContext data = Data.context(dir);
    ArtifactRef ref = check.definitions().iterator().next();
    try (InputStream document = Objects.requireNonNull(check.openDefinition(ref))) {
      CheckResult.Measurement result =
          (CheckResult.Measurement)
              check.execute(
                  new CheckContext(
                      dir,
                      data.files(),
                      data.parameters(),
                      ref,
                      AssertionDefinition.read(document.readAllBytes()).value(),
                      configuration == null
                          ? null
                          : (JsonObject) OffJson.parse(configuration.getBytes(UTF_8)).value(),
                      output,
                      data.deadline()));
      String evidence =
          result.evidence().isEmpty()
              ? ""
              : Files.readString(output.resolve(result.evidence().getFirst().path()))
                  .replaceAll("\\n *", "")
                  .replace("\": ", "\":");
      return new Run(
          result.status(),
          result.value() == null ? null : result.value().value(),
          Objects.requireNonNullElse(result.details(), new JsonObject(Map.of())),
          result.limitations(),
          evidence);
    } catch (IOException | InterruptedException e) {
      throw new AssertionError(e);
    }
  }

  /** A table with these columns and one row of numbers. */
  private void table(String... columns) {
    StringBuilder values = new StringBuilder("1");
    values.append(", 1".repeat(columns.length - 1));
    Data.geoPackage(
        dir.resolve("a.gpkg"),
        "CREATE TABLE T (" + String.join(", ", columns) + ")",
        Data.listed("T"),
        "INSERT INTO T VALUES (" + values + ")");
  }

  private void describe(String more) {
    Data.description(dir, Data.type("a.gpkg", "T", more));
  }

  private static String additions(String... entries) {
    return TYPE + ", \"additions\": { " + String.join(", ", entries) + " }";
  }

  private static String entry(String name, String members) {
    return "\"" + name + "\": { " + members + " }";
  }

  // ---- what counts ---------------------------------------------------------------------------

  @Test
  void typesAndAllColumnsCountAndWhatIsNotDescribedIsKey() {
    table("a", "b", "c");
    describe(additions(entry("a", STRING)));

    Run all = run(ALL);

    // the type and the column a are explained; a is text, so not key
    assertThat(all.elements()).isEqualTo("1/3 2/4");
    assertThat(all.value()).isEqualTo("0.5");
    assertThat(all.status()).isEqualTo(ExecutionStatus.COMPLETED);
    assertThat(all.count("NOT_DESCRIBED")).isEqualTo(2);
    assertThat(all.evidence()).contains("\"counts\":{\"total\":4,\"met\":2,\"notAssessable\":0}");
    assertThat(all.gaps())
        .contains("{\"place\":{\"file\":\"a.gpkg\",\"type\":\"T\",\"property\":\"b\"}}");

    Run key = run(KEY);
    assertThat(key.elements()).isEqualTo(all.elements());
    assertThat(key.value()).isEqualTo("0.333333333333");
    assertThat(key.evidence()).contains("\"counts\":{\"total\":3,\"met\":1,\"notAssessable\":0}");
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "\"type\": \"string\", \"x-ogc-role\": \"id\" | true",
        "\"format\": \"geometry-point\" | true",
        "\"type\": \"string\", \"x-ogc-role\": \"reference\" | true",
        "\"type\": \"string\", \"enum\": [\"1\"] | true",
        "\"type\": \"number\", \"x-ogc-unit\": \"m\" | true",
        "\"type\": \"object\" | true",
        "\"type\": \"string\" | false",
        "\"type\": \"boolean\" | false",
        "\"type\": \"string\", \"format\": \"date\" | false"
      })
  void theKindDecidesWhatIsKey(String members, boolean isKey) {
    table("a");
    describe(additions(entry("a", TEXT + members)));
    assertThat(run(ALL).elements()).isEqualTo(isKey ? "2/2 2/2" : "1/1 2/2");
  }

  @Test
  void aPropertyThatTheDataDoesNotHaveDoesNotCount() {
    table("a");
    Data.model(dir, entry("used", STRING) + ", " + entry("missing", "\"type\": \"number\""));
    describe(", \"model\": \"m.json\", \"properties\": { \"used\": { \"from\": \"a\" } }");
    // the model has no title either
    assertThat(run(ALL).elements()).isEqualTo("0/1 1/2");
  }

  @Test
  void twoTypesWithTheSameColumnGiveTwoGapsAndEmptyColumnsCount() {
    Data.geoPackage(
        dir.resolve("a.gpkg"),
        "CREATE TABLE T (a)",
        "CREATE TABLE U (a)",
        Data.listed("T"),
        Data.listed("U"));
    Data.description(dir, Data.type("a.gpkg", "T", TYPE) + ", " + Data.type("a.gpkg", "U", TYPE));
    Run run = run(ALL);
    assertThat(run.elements()).isEqualTo("2/4 2/4");
    assertThat(run.count("NOT_DESCRIBED")).isEqualTo(2);
  }

  @Test
  void fieldsOfAValueAndLinksFollowTheirProperty() {
    Data.geoPackage(
        dir.resolve("a.gpkg"),
        "CREATE TABLE T (k INTEGER PRIMARY KEY, a, b)",
        "CREATE TABLE U (of_, c)",
        Data.listed("T"),
        Data.listed("U"));
    Data.model(
        dir,
        entry(
                "both",
                "\"title\": \"District and number\", \"type\": \"string\", \"x-ogc-role\": \"id\"")
            + ", "
            + entry("state", "\"title\": \"C\", \"type\": \"string\", \"enum\": [\"1\"]"));
    Data.description(
        dir,
        Data.type(
                "a.gpkg",
                "T",
                """
                , "model": "m.json", "properties": {
                  "both": { "from": ["a", "b"], "separator": "" },
                  "state": { "from": "c",
                    "linked": { "file": "a.gpkg", "source": "U", "via": "of_" } } }
                """
                    + ", \"additions\": { "
                    + entry("k", STRING)
                    + " }")
            + ", "
            + Data.type("a.gpkg", "U", TYPE));

    Run run = run(ALL);

    // T has no title; the title of state is only the name of its column, also for the link
    assertThat(run.elements()).isEqualTo("3/6 4/7");
    assertThat(run.count("REPEATS_NAME")).isEqualTo(2);
    assertThat(run.gaps()).contains("\"property\":\"of_\"", "\"property\":\"c\"");
  }

  @Test
  void anElementOfSeveralPropertiesIsKeyAndExplainedIfOneOfThemIs() {
    table("a");
    Data.model(
        dir,
        entry("text", "\"type\": \"string\"")
            + ", "
            + entry("size", TEXT + "\"type\": \"number\"")
            + ", "
            + entry("name", "\"title\": \"Name\", \"type\": \"string\""));
    String properties =
        ", \"model\": \"m.json\", \"properties\": { \"text\": { \"from\": \"a\" }, \"size\": {"
            + " \"from\": \"a\" }, \"name\": { \"from\": \"a\" } }";
    describe(properties);
    Run run = run(ALL);
    assertThat(run.elements()).isEqualTo("0/2 0/2");
    // the closest explanation has only no unit
    assertThat(run.count("UNIT_MISSING")).isEqualTo(1);

    Data.model(
        dir,
        entry("text", STRING)
            + ", "
            + entry("size", "\"type\": \"number\"")
            + ", "
            + entry("name", "\"type\": \"string\""));
    assertThat(run(ALL).elements()).isEqualTo("1/2 1/2");
  }

  // ---- when something is explained -----------------------------------------------------------

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      nullValues = "-",
      value = {
        "width | \"title\": \"Width\", \"description\": \"Width\", \"type\": \"string\" | REPEATS_NAME",
        "width | \"title\": \"Width\", \"description\": \"Width of it\", \"type\": \"string\" | -",
        "V_MAX | \"title\": \"Speed limit\", \"type\": \"number\", \"x-ogc-unit\": \"km/h\" | -",
        "V_MAX | \"title\": \"Speed limit\", \"type\": \"number\" | UNIT_MISSING",
        "V_MAX | \"title\": \"Speed limit\", \"type\": \"integer\" | UNIT_MISSING",
        "V_MAX | \"title\": \"Lanes\", \"type\": \"integer\", \"x-ogc-unit\": \"1\" | -",
        "V_MAX | \"title\": \"v max\", \"type\": \"number\" | REPEATS_NAME",
        "V_MAX | \"type\": \"number\" | NO_EXPLANATION",
        "V_MAX | \"title\": \"...\", \"type\": \"string\" | NO_EXPLANATION",
        "a | \"title\": \"Number\", \"type\": \"integer\", \"x-ogc-role\": \"id\" | -",
        "a | \"title\": \"Park\", \"type\": \"integer\", \"x-ogc-role\": \"reference\" | -",
        "a | \"title\": \"Class\", \"type\": \"integer\", \"enum\": [1] | -"
      })
  void everyElementHasAtMostOneReason(String column, String members, @Nullable String reason) {
    table(column);
    describe(additions(entry(column, members)));
    Run run = run(ALL);
    assertThat(run.detail("explainedElements")).isEqualTo(reason == null ? "2" : "1");
    if (reason != null) {
      assertThat(run.gaps()).contains("\"code\":\"" + reason + "\"").containsOnlyOnce("\"place\"");
    }
  }

  @Test
  void theNameInTheModelAndTheShortNameInTheDataAreNames() {
    Data.gml(
        dir.resolve("a.gml"), "<t:T><t:p><t:In><t:wide>1</t:wide></t:In></t:p><t:q>1</t:q></t:T>");
    Data.model(
        dir,
        entry("breadth", "\"title\": \"Breadth\", \"description\": \"wide\", \"type\": \"string\"")
            + ", "
            + entry("other", "\"title\": \"t:q\", \"type\": \"string\""));
    Data.description(
        dir,
        Data.type(
            "a.gml",
            "t:T",
            ", \"model\": \"m.json\", \"properties\": { \"breadth\": { \"from\": \"t:p/t:In/t:wide\" },"
                + " \"other\": { \"from\": \"t:q\" } }"));
    Run run = run(ALL);
    assertThat(run.count("REPEATS_NAME")).isEqualTo(2);
  }

  @Test
  void aTypeWithoutExplanationIsOneGapAndKeyGapsSayThatTheyAreKey() {
    table("a", "b");
    Data.description(
        dir,
        Data.type(
            "a.gpkg",
            "T",
            ", \"title\": \"t\", \"additions\": { "
                + entry("a", "\"type\": \"string\"")
                + ", "
                + entry("b", STRING)
                + " }"));

    Run all = run(ALL);

    assertThat(all.elements()).isEqualTo("0/1 1/3");
    assertThat(all.gaps())
        .contains(
            "\"code\":\"REPEATS_NAME\",\"message\":\"The title and the description of this key"
                + " element only repeat its name.\",\"count\":1,\"occurrences\":[{\"place\":"
                + "{\"file\":\"a.gpkg\",\"type\":\"T\"}}]",
            "\"code\":\"NO_EXPLANATION\",\"message\":\"This element has no title or description with"
                + " a word in it. It is not a key element.\"");
    Run key = run(KEY);
    assertThat(key.value()).isEqualTo("0");
    assertThat(key.gaps()).contains("REPEATS_NAME").doesNotContain("NO_EXPLANATION");
  }

  // ---- nested parts --------------------------------------------------------------------------

  private Run address(String... additions) {
    Data.gml(
        dir.resolve("a.gml"),
        "<t:T><t:address><t:A><t:street>s</t:street><t:town>t</t:town><t:no/></t:A></t:address></t:T>",
        "<t:T><t:address><t:A><t:town>t</t:town></t:A></t:address></t:T>");
    Data.description(dir, Data.type("a.gml", "t:T", additions(additions)));
    return run(ALL);
  }

  @Test
  void onlyTheNamedPartsOfAPropertyCountAndTheOthersAreHints() {
    Run run = address(entry("t:address/t:A/t:street", STRING));
    assertThat(run.elements()).isEqualTo("1/1 2/2");
    assertThat(run.hints())
        .contains(
            "\"code\":\"PARTS_NOT_DESCRIBED\"",
            "\"count\":1,\"occurrences\":[{\"place\":{\"file\":\"a.gml\",\"type\":\"t:T\","
                + "\"property\":\"t:address/t:A/t:town\"},\"measured\":[{\"name\":\"objects\","
                + "\"value\":2,\"unit\":\"1\"}]}]");
    assertThat(run(KEY).hints()).isEqualTo(run.hints());
    assertThat(run(CODES).hints()).isEqualTo("\"hints\":[],");

    run = address(entry("t:address/t:A/t:street", STRING), entry("t:address/t:A/t:town", STRING));
    assertThat(run.elements()).isEqualTo("1/1 3/3");
    assertThat(run.hints()).isEqualTo("\"hints\":[],");
  }

  @Test
  void aPropertyWithoutNamedPartsCountsOnceWithoutAHint() {
    Run run = address(entry("t:address", STRING));
    assertThat(run.elements()).isEqualTo("1/1 2/2");
    assertThat(run.hints()).isEqualTo("\"hints\":[],");
    assertThat(address().elements()).isEqualTo("1/2 1/2");
  }

  @Test
  void onlyTheInnerOneOfTwoExplainedPlacesCounts() {
    Run run =
        address(
            entry("t:address", "\"type\": \"object\""), entry("t:address/t:A/t:street", STRING));
    assertThat(run.elements()).isEqualTo("1/1 2/2");
    assertThat(run.count("PARTS_NOT_DESCRIBED")).isEqualTo(1);
    // what is inside a named part that counts is explained with it
    run = address(entry("t:address/t:A", STRING));
    assertThat(run.elements()).isEqualTo("1/1 2/2");
    assertThat(run.hints()).isEqualTo("\"hints\":[],");
  }

  @Test
  void aNamedPathThatNoObjectHasCounts() {
    Run run = address(entry("t:address/t:A/t:street", STRING), entry("t:never", STRING));
    assertThat(run.elements()).isEqualTo("1/1 3/3");
    assertThat(run.count("PATH_NEVER_FOUND")).isEqualTo(1);
  }

  @Test
  void attributesAndTheInsideOfGeometriesAreNoPartsThatAreLeftOut() {
    Data.gml(
        dir.resolve("a.gml"),
        """
        <t:T><t:p code="c"><t:In xlink:href="#x" a="b"><t:named>1</t:named><t:href xlink:href="#y"/>
          <t:size uom="m">2</t:size>
          <t:at><gml:Point gml:id="g"><gml:name>n</gml:name><gml:pos>1 2</gml:pos></gml:Point></t:at>
        </t:In></t:p></t:T>
        """,
        "<t:T><t:rel><t:Ref xlink:href='#x'/></t:rel></t:T>");
    Data.description(
        dir,
        Data.type(
            "a.gml",
            "t:T",
            additions(
                entry("t:p/t:In/t:named", STRING), entry("t:rel/t:Ref/@xlink:href", STRING))));
    Run run = run(ALL);
    assertThat(run.elements()).isEqualTo("1/1 3/3");
    assertThat(run.count("PARTS_NOT_DESCRIBED")).isEqualTo(3);
    assertThat(run.hints())
        .contains(
            "\"property\":\"t:p/t:In/t:href\"",
            "\"property\":\"t:p/t:In/t:size\"",
            "\"property\":\"t:p/t:In/t:at/gml:Point\"");
  }

  // ---- text that looks like codes ------------------------------------------------------------

  private Run values(int objects, int different, String column, String members) {
    Data.geoPackage(
        dir.resolve("a.gpkg"),
        "CREATE TABLE T (a)",
        Data.listed("T"),
        ("WITH RECURSIVE n(i) AS (SELECT 1 UNION ALL SELECT i + 1 FROM n LIMIT %d) INSERT INTO T"
                + " SELECT %s FROM n")
            .formatted(objects, column.replace("#", "(i % " + different + ")")));
    describe(additions(entry("a", members)));
    Run run = run(ALL);
    try {
      Files.delete(dir.resolve("a.gpkg"));
    } catch (IOException e) {
      throw new AssertionError(e);
    }
    return run;
  }

  @Test
  void aTextWithFewValuesInManyObjectsLooksLikeCodes() {
    Run run = values(100, 20, "'secret ' || #", STRING);
    assertThat(run.hints())
        .contains(
            "\"code\":\"LOOKS_LIKE_CODES\"",
            "\"property\":\"a\"},\"measured\":[{\"name\":\"differentValues\",\"value\":20,\"unit\":\"1\"}]")
        .doesNotContain("secret");
    assertThat(run.elements()).isEqualTo("1/1 2/2");

    assertThat(values(100, 21, "#", STRING).count("LOOKS_LIKE_CODES")).isZero();
    assertThat(values(99, 2, "#", STRING).count("LOOKS_LIKE_CODES")).isZero();
    // only text
    String date = STRING + ", \"format\": \"date\"";
    assertThat(values(100, 2, "#", date).count("LOOKS_LIKE_CODES")).isZero();
    // objects without a value do not count
    assertThat(values(200, 2, "CASE # WHEN 1 THEN 'x' END", STRING).hints())
        .contains("\"value\":1,");
    assertThat(values(199, 2, "CASE # WHEN 0 THEN 'x' END", STRING).count("LOOKS_LIKE_CODES"))
        .isZero();
    // what stands for nothing is no value, and an image is no text
    String nothing = STRING + ", \"x-ogc-nullValues\": [\"0\"]";
    assertThat(values(300, 3, "#", nothing).hints()).contains("\"value\":2,");
    assertThat(values(100, 2, "x'0102'", STRING).count("LOOKS_LIKE_CODES")).isZero();
  }

  @Test
  void textInGmlLooksLikeCodesToo() {
    String[] objects = new String[100];
    for (int i = 0; i < objects.length; i++) {
      objects[i] =
          "<t:T><t:a> v" + i % 3 + " </t:a><t:b><t:c>v" + i + "</t:c></t:b><t:d t:e='x'/></t:T>";
    }
    Data.gml(dir.resolve("a.gml"), objects);
    Data.description(
        dir,
        Data.type(
            "a.gml",
            "t:T",
            additions(entry("t:a", STRING), entry("t:b", STRING), entry("t:d/@t:e", STRING))));
    Run run = run(KEY);
    assertThat(run.count("LOOKS_LIKE_CODES")).isEqualTo(2);
    assertThat(run.hints())
        .contains(
            "\"property\":\"t:a\"},\"measured\":[{\"name\":\"differentValues\",\"value\":3,",
            "\"property\":\"t:d/@t:e\"},\"measured\":[{\"name\":\"differentValues\",\"value\":1,");
  }

  // ---- codes ---------------------------------------------------------------------------------

  private static final String CLASSES =
      "\"oneOf\": [ { \"const\": \"1\", \"title\": \"Main road\" }, { \"const\": \"2\","
          + " \"title\": \"2\", \"description\": \"2.\" }, { \"const\": \"3\" }, { \"const\": \"4\","
          + " \"title\": \"four\" } ]";

  private void codes(String members, String... values) {
    String[] sql = new String[values.length + 2];
    sql[0] = "CREATE TABLE T (a TEXT)";
    sql[1] = Data.listed("T");
    for (int i = 0; i < values.length; i++) {
      sql[i + 2] = "INSERT INTO T VALUES ('" + values[i] + "')";
    }
    Data.geoPackage(dir.resolve("a.gpkg"), sql);
    describe(additions(entry("a", members)));
  }

  @Test
  void codesAreCountedPerElementWithTheirObjects() {
    codes(STRING + ", " + CLASSES, "1", "2", "3", "99", "99", "1", "4");

    Run run = run(CODES);

    assertThat(run.codes()).isEqualTo("2/5 3+4");
    assertThat(run.value()).isEqualTo("0.4");
    assertThat(run.count("CODE_NOT_EXPLAINED")).isEqualTo(3);
    assertThat(run.gaps())
        .contains(
            "\"message\":\"The description does not say which listed code this code stands for.\","
                + "\"count\":1,\"occurrences\":[{\"place\":{\"file\":\"a.gpkg\",\"type\":\"T\","
                + "\"property\":\"a\",\"object\":4},\"codeInUse\":\"99\",\"measured\":[{\"name\":"
                + "\"objects\",\"value\":2,\"unit\":\"1\"}]}]",
            "\"message\":\"The listed code that this code stands for has no explanation that says"
                + " more than the code.\",\"count\":2")
        .contains("\"codeInUse\":\"2\"", "\"codeInUse\":\"3\"");
  }

  @Test
  void aTitleThatRepeatsTheCodeOfTheDataExplainsNothing() {
    table("a");
    Data.model(dir, entry("class", STRING + ", " + CLASSES));
    for (String code : List.of("Main road", "HS")) {
      Data.geoPackage(
          dir.resolve(code + ".gpkg"),
          "CREATE TABLE T (a)",
          Data.listed("T"),
          "INSERT INTO T VALUES ('" + code + "')");
      Data.description(
          dir,
          Data.type(
              code + ".gpkg",
              "T",
              ", \"model\": \"m.json\", \"properties\": { \"class\": { \"from\": \"a\", \"codes\": { \""
                  + code
                  + "\": \"1\" } } }"));
      assertThat(run(CODES).codes()).isEqualTo(code.equals("HS") ? "1/1 1+0" : "0/1 0+1");
    }
  }

  @Test
  void codesOfAListThatIsOnlyAnAddressAreNotExplained() {
    String list = "https://example.org/codes";
    codes(STRING + ", \"x-ogc-codelistUri\": \"" + list + "\"", "1", list + "/2");
    Run run = run(CODES);
    assertThat(run.codes()).isEqualTo("0/2 0+2");
    assertThat(run.value()).isEqualTo("0");
  }

  @Test
  void longCodesAreCutButStayDifferentGaps() {
    String address = "https://example.org/" + "x".repeat(50);
    codes(STRING + ", " + CLASSES, "ü".repeat(60) + "1", "ü".repeat(60) + "2", address + "/oak");
    Run run = run(CODES);
    assertThat(run.count("CODE_NOT_EXPLAINED")).isEqualTo(3);
    assertThat(run.gaps().split("\"codeInUse\":\"" + "ü".repeat(49) + "…\"", -1)).hasSize(3);
    assertThat(run.gaps()).contains("\"codeInUse\":\"…" + "x".repeat(45) + "/oak\"");
  }

  @Test
  void aCodeOnALinkedObjectIsReportedAtItsOwnType() {
    Data.gml(
        dir.resolve("a.gml"),
        "<t:T gml:id='x1'/>",
        "<t:U gml:id='u1'><t:of xlink:href='#x1'/><t:state>good</t:state></t:U>");
    Data.model(dir, entry("condition", STRING + ", " + CLASSES));
    Data.description(
        dir,
        Data.type(
            "a.gml",
            "t:T",
            """
            , "model": "m.json", "properties": { "condition": { "from": "t:state",
              "linked": { "file": "a.gml", "source": "t:U", "via": "t:of" } } }
            """));
    assertThat(run(CODES).gaps())
        .contains(
            "{\"file\":\"a.gml\",\"type\":\"t:T\",\"property\":\"condition\",\"object\":\"x1\"},"
                + "\"codeInUse\":\"good\"");
  }

  // ---- all three -----------------------------------------------------------------------------

  @Test
  void withoutCodesThereIsNothingToAssess() {
    table("a");
    describe(TYPE);
    Run run = run(CODES);
    assertThat(run.status()).isEqualTo(ExecutionStatus.INCONCLUSIVE);
    assertThat(run.value()).isNull();
    assertThat(run.limitations()).containsExactly("NOTHING_TO_ASSESS");
    assertThat(run.codes()).isEqualTo("0/0 0+0");
    assertThat(run.evidence()).contains("\"counts\":{\"total\":0,\"met\":0,\"notAssessable\":0}");
  }

  @Test
  void invalidInputGivesNoValueAndItsErrors() {
    table("a");
    describe(additions(entry("b", STRING)));
    for (DocumentationCheck check : List.of(KEY, ALL, CODES)) {
      Run run = run(check);
      assertThat(run.value()).isNull();
      assertThat(run.limitations()).containsExactly("DESCRIPTION_INVALID");
      assertThat(run.gaps()).contains("COLUMN_NOT_FOUND");
    }
    Data.write(dir.resolve("a.gpkg"), "no data");
    assertThat(run(ALL).limitations()).containsExactly("DATASET_UNREADABLE");
  }

  @Test
  void limitsOfTheEvidenceChangeNoNumber() {
    table("a", "b");
    describe(TYPE);
    Run run = run(ALL, "{\"maxOccurrencesPerGroup\": 1}");
    assertThat(run.elements()).isEqualTo("1/3 1/3");
    assertThat(run.evidence()).contains("\"count\":2,", "\"truncated\":true");
    run = run(ALL, "{\"limit\": 1}");
    assertThat(run.status()).isEqualTo(ExecutionStatus.ERROR);
    assertThat(run.limitations()).containsExactly("CHECK_CONFIGURATION_INVALID");
  }

  @Test
  void anotherDefinitionIsNotOpened() {
    assertThat(KEY.openDefinition(ALL.definitions().iterator().next())).isNull();
  }
}
