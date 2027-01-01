package org.openfitnessframework.off.checks.interoperability.description.internal;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Files at a limit are read, one more is {@code LIMIT_EXCEEDED} (PROJ-4 AC-22, AC-23, AC-27). */
class LimitsTest {

  private static final String SPONSOR =
      "\"SPONSOR\": { \"title\": \"Sponsor\", \"type\": \"string\" }";

  @TempDir Path dir;

  private static String many(int count, IntFunction<String> text) {
    return IntStream.range(0, count).mapToObj(text).collect(Collectors.joining(",\n"));
  }

  private void limit(String description, String model, String pointer, String... named) {
    List<DescriptionError> errors = TestData.errors(TestData.full(dir, description, model));
    assertThat(errors).hasSize(1);
    assertThat(errors.get(0).code()).isEqualTo(ErrorCode.LIMIT_EXCEEDED);
    assertThat(errors.get(0).pointer()).contains(pointer);
    assertThat(errors.get(0).message()).contains(named);
  }

  private void valid(String description, String model) {
    assertThat(TestData.errors(TestData.full(dir, description, model))).isEmpty();
  }

  private static String toSize(String text, int bytes) {
    return text + " ".repeat(bytes - text.getBytes(UTF_8).length);
  }

  @Test
  void oneMebibytePerFile() {
    int max = 1_048_576;
    valid(toSize(TestData.FULL, max), toSize(TestData.MODEL, max));
    limit(toSize(TestData.FULL, max + 1), TestData.MODEL, "", "1 MiB");
    limit(TestData.FULL, toSize(TestData.MODEL, max + 1), "", "1 MiB");
  }

  @Test
  void twoHundredObjectTypes() {
    IntFunction<String> type = i -> "{ \"file\": \"a.gpkg\", \"source\": \"t" + i + "\" }";
    String one = "{ \"file\": \"a.gpkg\", \"source\": \"tree\" }";
    valid(TestData.replace(TestData.SMALLEST, one, many(200, type)), TestData.MODEL);
    limit(
        TestData.replace(TestData.SMALLEST, one, many(201, type)),
        TestData.MODEL,
        "/objectTypes",
        "200 object types");
  }

  @Test
  void oneThousandPropertiesInAModelWithNestedOnes() {
    // the model has six properties, one of them nested
    IntFunction<String> property = i -> "\"p" + i + "\": { \"type\": \"string\" }";
    String none = TestData.replace(TestData.FULL, SPONSOR, "");
    String first = "\"id\": {";
    String full = TestData.replace(TestData.MODEL, first, many(994, property) + ", " + first);
    valid(none, full);
    limit(
        none,
        TestData.replace(TestData.MODEL, first, many(995, property) + ", " + first),
        "/properties/address/properties",
        "1,000 properties");
    limit(TestData.FULL, full, "/objectTypes/0/additions", "1,000 properties");
  }

  @Test
  void oneThousandAdditionsAndPlaces() {
    IntFunction<String> addition = i -> "\"a" + i + "\": { \"type\": \"string\" }";
    valid(TestData.replace(TestData.FULL, SPONSOR, many(994, addition)), TestData.MODEL);
    limit(
        TestData.replace(TestData.FULL, SPONSOR, many(995, addition)),
        TestData.MODEL,
        "/objectTypes/0/additions",
        "1,000 properties");
    limit(
        TestData.replace(
            TestData.FULL,
            "\"address/street\":",
            many(998, i -> "\"x" + i + "\": {}") + ", \"y\":"),
        TestData.MODEL,
        "/objectTypes/0/properties",
        "1,000 properties");
  }

  @Test
  void tenThousandCodes() {
    IntFunction<String> mapped = i -> "\"c" + i + "\": \"oak\"";
    String codes = "\"QX7\": \"oak\", \"QX8\": \"\"";
    valid(TestData.replace(TestData.FULL, codes, many(10_000, mapped)), TestData.MODEL);
    limit(
        TestData.replace(TestData.FULL, codes, many(10_001, mapped)),
        TestData.MODEL,
        "/objectTypes/0/properties/species/codes",
        "10,000 codes");

    valid(TestData.FULL, TestData.replace(TestData.MODEL, "[1, 2]", "[" + numbers(10_000) + "]"));
    limit(
        TestData.FULL,
        TestData.replace(TestData.MODEL, "[1, 2]", "[" + numbers(10_001) + "]"),
        "/properties/state/enum",
        "10,000 codes");

    IntFunction<String> explained = i -> "{ \"const\": \"d" + i + "\" }";
    String oak = "{ \"const\": \"https://example.org/trees/oak\", \"title\": \"Oak\" }";
    valid(TestData.FULL, TestData.replace(TestData.MODEL, oak, oak + "," + many(9_998, explained)));
    limit(
        TestData.FULL,
        TestData.replace(TestData.MODEL, oak, oak + "," + many(9_999, explained)),
        "/properties/species/oneOf",
        "10,000 codes");
    limit(
        TestData.FULL,
        TestData.replace(
            TestData.MODEL,
            "\"enum\": [1, 2]",
            "\"oneOf\": [{\"const\": -1}], \"enum\": [" + numbers(10_000) + "]"),
        "/properties/state/enum",
        "10,000 codes");
  }

  private static String numbers(int count) {
    return many(count, Integer::toString);
  }

  @Test
  void tenThousandCharactersInAnExplanation() {
    // a character outside the basic plane counts once
    String longest = "😀" + "ä".repeat(9_999);
    valid(
        TestData.FULL.replace("Trees", longest),
        TestData.MODEL.replace("\"Oak\"", "\"" + longest + "\""));
    String longer = longest + "x";
    limit(TestData.FULL.replace("Trees", longer), TestData.MODEL, "/title", "10,000 characters");
    limit(
        TestData.FULL,
        TestData.MODEL.replace("\"Oak\"", "\"" + longer + "\""),
        "/properties/species/oneOf/0/title",
        "10,000 characters");
  }

  @Test
  void tenLevelsOfNestedElements() {
    String street = "\"street\": { \"title\": \"Street\", \"type\": \"string\" }";
    valid(TestData.FULL, TestData.replace(TestData.MODEL, street, street + "," + nested(9)));
    limit(
        TestData.FULL,
        TestData.replace(TestData.MODEL, street, street + "," + nested(10)),
        "/properties/address/properties/n" + "/properties/n".repeat(9) + "/properties",
        "10 levels");
  }

  private static String nested(int levels) {
    return levels == 0
        ? "\"n\": { \"type\": \"string\" }"
        : "\"n\": { \"type\": \"object\", \"properties\": {" + nested(levels - 1) + "} }";
  }

  /** The limit is part of the spec (AC-23), so this test measures. */
  @Test
  void twoHundredObjectTypesOfFiftyPropertiesWithinTwoSeconds() {
    Map<String, String> files = new java.util.TreeMap<>();
    List<String> types = new ArrayList<>();
    for (int t = 0; t < 200; t++) {
      String properties =
          many(
              50,
              i ->
                  "\"p"
                      + i
                      + "\": { \"title\": \"Property "
                      + i
                      + "\", \"description\": \"What it means\", \"type\": \"string\","
                      + " \"oneOf\": [{\"const\": \"a\", \"title\": \"A\"}, {\"const\": \"b\"}] }");
      files.put(
          "m" + t + ".json",
          "{\"$schema\": \"https://json-schema.org/draft/2020-12/schema\", \"$id\":"
              + " \"https://example.org/m"
              + t
              + "\", \"type\": \"object\", \"properties\": {"
              + properties
              + "}}");
      types.add(
          "{\"file\": \"a.gpkg\", \"source\": \"t"
              + t
              + "\", \"model\": \"m"
              + t
              + ".json\", \"properties\": {"
              + many(
                  50, i -> "\"p" + i + "\": {\"from\": \"F" + i + "\", \"codes\": {\"1\": \"a\"}}")
              + "}}");
    }
    files.put(
        DescriptionReader.FILE_NAME,
        TestData.replace(
            TestData.SMALLEST,
            "{ \"file\": \"a.gpkg\", \"source\": \"tree\" }",
            String.join(",", types)));
    files.put("a.gpkg", "");
    var context = TestData.snapshot(dir, files);

    List<Long> millis = new ArrayList<>();
    for (int run = 0; run < 6; run++) {
      long start = System.nanoTime();
      List<Dataset> datasets = TestData.datasets(context);
      long end = System.nanoTime();
      assertThat(datasets.get(0).objectTypes()).hasSize(200);
      assertThat(datasets.get(0).objectTypes().get(199).locations()).hasSize(50);
      if (run > 0) {
        millis.add((end - start) / 1_000_000);
      }
    }
    millis.sort(null);

    System.out.println("PROJ-4 AC-23: 200 object types of 50 properties, ms per run: " + millis);
    assertThat(millis.get(2)).isLessThanOrEqualTo(2_000);
  }
}
