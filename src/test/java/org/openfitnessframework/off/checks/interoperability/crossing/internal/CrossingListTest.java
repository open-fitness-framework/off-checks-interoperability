package org.openfitnessframework.off.checks.interoperability.crossing.internal;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.Data;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceLimits;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceWriter;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.ListedPoint;
import org.openfitnessframework.off.checks.interoperability.example.RoadExamples;
import org.openfitnessframework.off.core.canon.Digests;
import org.openfitnessframework.off.core.definition.internal.CompiledSchema;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.OffJson;
import org.openfitnessframework.off.core.model.ArtifactRef;
import org.openfitnessframework.off.engine.spi.CheckContext;

/** The format of a list of crossings, its schema and the published list (PROJ-12 AC-1 to AC-3). */
class CrossingListTest {

  private static final String ID = "https://example.org/list/0.1";
  private static final String FORMAT = "https://open-fitness-framework.org/formats/crossings/0.1";
  private static final String POINT = "{\"type\":\"Point\",\"coordinates\":[10.5,50.25]}";
  private static final String FEATURE = feature("a", POINT);
  private static final CompiledSchema SCHEMA = schema();

  @TempDir Path dir;

  private static CompiledSchema schema() {
    try {
      byte[] document =
          Files.readAllBytes(RoadExamples.ARTIFACTS.resolve("schemas/crossings-0.1.json"));
      return CompiledSchema.compile((JsonObject) OffJson.parse(document).value(), "").value();
    } catch (java.io.IOException e) {
      throw new java.io.UncheckedIOException(e);
    }
  }

  private static String feature(String id, String geometry) {
    return "{\"type\":\"Feature\",\"id\":\"%s\",\"geometry\":%s,\"properties\":{}}"
        .formatted(id, geometry);
  }

  private static String list(String... features) {
    return "{\"type\":\"FeatureCollection\",\"format\":\"%s\",\"id\":\"%s\",\"title\":\"T\",\"features\":[%s]}"
        .formatted(FORMAT, ID, String.join(",", features));
  }

  private CrossingList read(byte[] list, String id) {
    CheckContext context = Data.context(dir);
    ArtifactRef ref = new ArtifactRef(id, Digests.sha256(list));
    return CrossingList.read(
        new CheckContext(
            dir,
            List.of(),
            context.parameters(),
            context.definitionRef(),
            context.definition(),
            null,
            dir,
            context.deadline(),
            wanted -> wanted.equals(ref) ? Optional.of(list) : Optional.empty()),
        ref);
  }

  private CrossingList read(String list) {
    return read(list.getBytes(UTF_8), ID);
  }

  /** The places of the problems as the evidence has them. */
  private String evidence(CrossingList list) throws Exception {
    EvidenceWriter evidence = new EvidenceWriter(new EvidenceLimits(100, 100));
    list.problems().forEach(evidence::gap);
    evidence.write(Data.context(dir));
    return Files.readString(dir.resolve(EvidenceWriter.FILE_NAME)).replaceAll("\\n *", "");
  }

  private static boolean isValid(String list) {
    return SCHEMA.validate((JsonObject) OffJson.parse(list.getBytes(UTF_8)).value(), "").isEmpty();
  }

  /** AC-2. */
  @Test
  void thePublishedListHasTheTenCrossings() throws Exception {
    String text = Files.readString(RoadExamples.CROSSINGS);
    assertThat(isValid(text)).isTrue();
    CrossingList list = read(text.getBytes(UTF_8), RoadExamples.CROSSINGS_ID);
    assertThat(list.problems()).isEmpty();
    assertThat(list.points().stream().map(ListedPoint::id))
        .containsExactly("1", "2", "3", "4", "5", "6", "7", "8", "9", "10");
    assertThat(list.points().get(3)).isEqualTo(new ListedPoint("4", 7.0876612, 55.4187944));
  }

  @Test
  void otherMembersAndAnyOrderAreAllowed() {
    String text =
        """
        { "bbox": [1, 2, 3, 4], "title": "T", "name": "x", "features": [
            { "properties": null, "id": "A_b-1.2", "geometry": { "coordinates": [-180, 90],
                "type": "Point" }, "type": "Feature", "more": 1 },
            { "properties": { "title": "Here", "km": 7 }, "id": "a", "geometry":
                { "type": "Point", "coordinates": [1.5e1, -90] }, "type": "Feature" } ],
          "id": "%s", "format": "%s", "type": "FeatureCollection" }
        """
            .formatted(ID, FORMAT);
    assertThat(isValid(text)).isTrue();
    assertThat(read(text).points())
        .containsExactly(new ListedPoint("A_b-1.2", -180, 90), new ListedPoint("a", 15, -90));
  }

  static Stream<Arguments> mistakes() {
    String longId = "x".repeat(51);
    return Stream.of(
        Arguments.of("[]", "\"pointer\": \"\"", false),
        Arguments.of(list(FEATURE).replace("FeatureCollection", "Feature"), "\"\"", true),
        Arguments.of(list(FEATURE).replace(FORMAT, FORMAT + "1"), "\"/format\"", true),
        Arguments.of(list(FEATURE).replace("\"format\"", "\"form\""), "\"\"", true),
        Arguments.of(list(FEATURE).replace(ID, ID + "1"), "\"/id\"", false),
        Arguments.of(list(FEATURE).replace("\"T\"", "\"\""), "\"/title\"", true),
        Arguments.of(list(), "\"/features\"", true),
        Arguments.of(
            list(FEATURE).replace("\"features\":[", "\"features\":1,\"x\":["),
            "\"/features\"",
            true),
        Arguments.of(list(FEATURE, "1"), "\"/features/1\"", true),
        Arguments.of(list(FEATURE.replace("Feature", "feature")), "\"/features/0\"", true),
        Arguments.of(list(FEATURE.replace("\"a\"", "1")), "\"/features/0/id\"", true),
        Arguments.of(list(FEATURE.replace("\"id\"", "\"ID\"")), "\"/features/0\"", true),
        Arguments.of(list(feature("", POINT)), "\"/features/0/id\"", true),
        Arguments.of(list(feature("ä", POINT)), "\"/features/0/id\"", true),
        Arguments.of(list(feature("a b", POINT)), "\"/features/0/id\"", true),
        Arguments.of(list(feature(longId, POINT)), "\"/features/0/id\"", true),
        Arguments.of(list(FEATURE, FEATURE), "\"/features/1/id\"", false),
        Arguments.of(list(FEATURE.replace("{}", "[]")), "\"/features/0/properties\"", true),
        Arguments.of(list(FEATURE.replace(",\"properties\":{}", "")), "\"/features/0\"", true),
        Arguments.of(
            list(FEATURE.replace("{}", "{\"title\":1}")), "\"/features/0/properties/title\"", true),
        Arguments.of(list(feature("a", "null")), "\"/features/0/geometry\"", true),
        Arguments.of(
            list(feature("a", POINT.replace("Point", "Line"))), "\"/features/0/geometry\"", true),
        Arguments.of(list(feature("a", "{\"type\":\"Point\"}")), "\"/features/0/geometry\"", true),
        Arguments.of(
            list(feature("a", POINT.replace("50.25", "90.1"))), "geometry/coordinates\"", true),
        Arguments.of(
            list(feature("a", POINT.replace("10.5", "180.1"))), "geometry/coordinates\"", true),
        Arguments.of(
            list(feature("a", POINT.replace("10.5", "1e999"))), "geometry/coordinates\"", true),
        Arguments.of(
            list(feature("a", POINT.replace("50.25", "50,1"))), "geometry/coordinates\"", true),
        Arguments.of(
            list(feature("a", POINT.replace("10.5,", ""))), "geometry/coordinates\"", true),
        Arguments.of(
            list(feature("a", POINT.replace("10.5", "\"10\""))), "geometry/coordinates\"", true),
        Arguments.of(
            list(Collections.nCopies(1_001, FEATURE).toArray(String[]::new)),
            "\"/features\"",
            true));
  }

  /** AC-3; the schema refuses the same, except what it cannot express. */
  @ParameterizedTest
  @MethodSource("mistakes")
  void everyMistakeIsNamedWithItsPlace(String text, String pointer, boolean inSchema)
      throws Exception {
    CrossingList list = read(text);
    assertThat(list.points()).isEmpty();
    assertThat(list.problems()).hasSize(1);
    assertThat(evidence(list)).contains("CROSSINGS_UNUSABLE", "\"" + ID + "\"", pointer + "}");
    if (!text.equals("[]")) {
      assertThat(isValid(text)).isEqualTo(!inSchema);
    }
  }

  @Test
  void allMistakesAreNamedTogether() {
    assertThat(read(list(feature("", "null"), FEATURE, FEATURE)).problems()).hasSize(3);
  }

  @Test
  void whatIsNoJsonIsNamedWithItsPlace() throws Exception {
    assertThat(evidence(read("{\n  \"type\": x }"))).contains("\"line\": 2,");
    assertThat(evidence(read("{\"a\":1,\"a\":2}"))).contains("has a member twice");
    assertThat(read(new byte[] {(byte) 0xff}, ID).problems()).hasSize(1);
    assertThat(read("[".repeat(100)).problems()).isNotEmpty();
  }

  /** AC-3: exactly 1 MiB and 1,000 crossings are allowed. */
  @Test
  void theLimitsThemselvesAreAllowed() {
    String[] features = new String[CrossingList.MAX_CROSSINGS];
    for (int i = 0; i < features.length; i++) {
      features[i] = feature("c" + i, POINT);
    }
    String text = list(features);
    String full = text + " ".repeat(CrossingList.MAX_BYTES - text.length());
    assertThat(read(full).points()).hasSize(1_000);
    assertThat(isValid(text)).isTrue();
    CrossingList larger = read(full + " ");
    assertThat(larger.points()).isEmpty();
    assertThat(larger.problems().getFirst().message()).contains("larger than 1 MiB");
  }
}
