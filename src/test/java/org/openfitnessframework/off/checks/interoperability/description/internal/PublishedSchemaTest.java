package org.openfitnessframework.off.checks.interoperability.description.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.openfitnessframework.off.checks.interoperability.description.internal.Mistakes.Mistake;
import org.openfitnessframework.off.checks.interoperability.e2e.InspireRoads;
import org.openfitnessframework.off.checks.interoperability.e2e.ParksAndTrees;
import org.openfitnessframework.off.core.Violation;
import org.openfitnessframework.off.core.definition.internal.CompiledSchema;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.JsonString;
import org.openfitnessframework.off.core.json.JsonValue;

/** The published JSON Schema of {@code dataset-description.json} (PROJ-4 AC-24). */
class PublishedSchemaTest {

  private static final JsonObject DOCUMENT =
      TestData.json(
          read(
              Path.of(System.getProperty("artifacts", "artifacts"))
                  .resolve("schemas/dataset-description-0.1.json")));
  private static final CompiledSchema SCHEMA = CompiledSchema.compile(DOCUMENT, "").value();

  private static String read(Path file) {
    try {
      return Files.readString(file);
    } catch (IOException e) {
      throw new java.io.UncheckedIOException(e);
    }
  }

  private static List<Violation> check(String description) {
    return SCHEMA.validate(TestData.json(description), "");
  }

  static Stream<Mistake> expressible() {
    return Mistakes.all().stream().filter(Mistake::schema);
  }

  static Stream<Mistake> others() {
    // what is no JSON object without duplicate members cannot be given to a schema
    return Mistakes.all().stream()
        .filter(m -> !m.schema() && !m.inModel())
        .filter(m -> m.code() != ErrorCode.SYNTAX_INVALID)
        .filter(m -> m.code() != ErrorCode.MEMBER_DUPLICATE)
        .filter(m -> m.code() != ErrorCode.LIMIT_EXCEEDED);
  }

  @Test
  void everyExampleIsValid() {
    assertThat(check(TestData.SMALLEST)).isEmpty();
    assertThat(check(TestData.FULL)).isEmpty();
    List<Path> descriptions =
        ParksAndTrees.publishedFiles().stream()
            .filter(f -> f.endsWith(DescriptionReader.FILE_NAME))
            .toList();
    assertThat(descriptions).hasSize(2).allSatisfy(f -> assertThat(check(read(f))).isEmpty());
  }

  @Test
  void theDescriptionsForInspireRoadsAndTheirGuideAreValid() {
    for (String version : List.of("4.0", "5.0")) {
      Path description =
          InspireRoads.ARTIFACTS.resolve(
              "descriptions/inspire-roads/gml-" + version + "/dataset-description.json");
      assertThat(check(read(description))).isEmpty();
    }
    String guide = read(InspireRoads.ARTIFACTS.resolveSibling("docs/road-core-model.md"));
    assertThat(guide.lines().count()).isLessThanOrEqualTo(120);
    String example = guide.substring(guide.indexOf("```json") + 7);
    assertThat(check(example.substring(0, example.indexOf("```")))).isEmpty();
  }

  @ParameterizedTest
  @MethodSource("expressible")
  void aMistakeThatTheSchemaCanExpressIsNotValid(Mistake mistake) {
    assertThat(check(mistake.description())).isNotEmpty();
  }

  @ParameterizedTest
  @MethodSource("others")
  void theOtherMistakesNeedTheReader(Mistake mistake) {
    assertThat(check(mistake.description())).isEmpty();
  }

  @Test
  void everyMemberIsExplained() {
    List<String> without = new ArrayList<>();
    members(DOCUMENT, "", without);

    assertThat(without).isEmpty();
  }

  /** Collects the members without a description; {@code properties} of a schema holds members. */
  private static void members(JsonValue value, String path, List<String> without) {
    if (!(value instanceof JsonObject schema)) {
      return;
    }
    schema
        .members()
        .forEach((name, child) -> {
          if (name.equals("properties")
              && child instanceof JsonObject named
              && !path.endsWith("/if")) {
            named
                .members()
                .forEach((member, explained) -> {
                  String place = path + "/" + member;
                  if (!(explained instanceof JsonObject o
                      && o.members().get("description") instanceof JsonString)) {
                    without.add(place);
                  }
                  members(explained, place, without);
                });
          } else {
            members(child, path + "/" + name, without);
          }
        });
  }
}
