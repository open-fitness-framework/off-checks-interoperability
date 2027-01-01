package org.openfitnessframework.off.checks.interoperability.evidence.internal;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.openfitnessframework.off.core.canon.Digests;
import org.openfitnessframework.off.core.json.JsonArray;
import org.openfitnessframework.off.core.json.JsonNumber;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.JsonString;
import org.openfitnessframework.off.core.json.JsonValue;
import org.openfitnessframework.off.core.json.OffJson;
import org.openfitnessframework.off.core.model.ArtifactRef;
import org.openfitnessframework.off.core.model.AssertionDefinition;
import org.openfitnessframework.off.core.model.EvidenceRole;
import org.openfitnessframework.off.core.model.Outcome;
import org.openfitnessframework.off.engine.spi.CheckContext;
import org.openfitnessframework.off.engine.spi.CheckResult;
import org.openfitnessframework.off.engine.spi.EvidenceFile;

/** The evidence file (PROJ-3 AC-25 to AC-32, EC-7 to EC-10). */
class EvidenceWriterTest {

  private static final EvidenceLimits DEFAULTS = EvidenceLimits.read(null).orElseThrow();
  private static final String ID = "https://example.org/defs/sample/evidence/1.0";

  @TempDir Path dir;

  private enum Kind implements FindingKind {
    NO_VALUE("The property has no value."),
    TOO_MANY("The type {name} has {number} objects without a value."),
    FAR_APART("The ends at {address} are apart.") {
      @Override
      public List<Quantity> quantities() {
        return List.of(new Quantity("distance", "m"), new Quantity("height", "m"));
      }
    },
    notACode("The code is not written as a code.");

    private final String message;

    Kind(String message) {
      this.message = message;
    }

    @Override
    public String message() {
      return message;
    }
  }

  private CheckContext context(Path output, String kind, String parameters) {
    String measurement =
        kind.equals("test")
            ? ""
            : ", \"valueType\": \"integer\", \"unit\": \"http://qudt.org/vocab/unit/UNITLESS\"";
    byte[] document =
        """
        {"specVersion": "0.3-draft", "type": "AssertionDefinition", "id": "%s", "version": "1.0",
         "kind": "%s", "name": "Sample", "assessedProperty": "https://example.org/p",
         "parameterSchema": {"type": "object"}, "interpretation": "Sample.",
         "indeterminateCases": []%s}
        """
            .formatted(ID, kind, measurement)
            .getBytes(UTF_8);
    return new CheckContext(
        dir,
        List.of(),
        (JsonObject) OffJson.parse(parameters.getBytes(UTF_8)).value(),
        new ArtifactRef(ID, Digests.sha256(document)),
        AssertionDefinition.read(document).value(),
        null,
        output,
        Instant.EPOCH);
  }

  private CheckContext context() {
    return context(dir, "test", "{}");
  }

  private String write(EvidenceWriter evidence) {
    try {
      EvidenceFile file = evidence.write(context());
      return Files.readString(dir.resolve(file.path()), UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static JsonObject read(String json) {
    return (JsonObject) OffJson.parse(json.getBytes(UTF_8)).value();
  }

  private static JsonValue at(JsonValue value, Object... path) {
    JsonValue v = value;
    for (Object step : path) {
      v =
          step instanceof Integer i
              ? ((JsonArray) v).elements().get(i)
              : ((JsonObject) v).get((String) step).orElseThrow();
    }
    return v;
  }

  private static long number(JsonValue value, Object... path) {
    return Long.parseLong(((JsonNumber) at(value, path)).text());
  }

  private static String text(JsonValue value, Object... path) {
    return ((JsonString) at(value, path)).value();
  }

  private static int size(JsonValue value, Object... path) {
    return ((JsonArray) at(value, path)).elements().size();
  }

  private static Finding noValue(long row) {
    return Finding.of(
        Kind.NO_VALUE, Place.file("data/a.bin").type("t").property("p").object(Part.row(row)));
  }

  private static EvidenceLimits limits(int groups, int occurrences) {
    return new EvidenceLimits(groups, occurrences);
  }

  @Test
  void theFileIsExactlyAsDocumented() throws IOException {
    EvidenceWriter evidence = new EvidenceWriter(DEFAULTS);
    evidence.met();
    evidence.met();
    evidence.notAssessable();
    evidence.gap(noValue(7));
    evidence.gap(
        Finding.of(
                Kind.FAR_APART, Place.ofProperty("line").object(Part.id("id.1")), Part.id("id.1"))
            .measured(new BigDecimal("15.20"), new BigDecimal("1E+2")));
    evidence.gap(noValue(9));
    evidence.hint(Finding.of(Kind.TOO_MANY, Place.ofType("t"), Part.name("t"), Part.number(3)));
    CheckContext context =
        context(
            dir,
            "test",
            """
            {"z": [1, true, null], "list": {"id": "https://example.org/a", "digest":
             {"value": "00", "algorithm": "sha-256"}}}
            """);

    EvidenceFile file = evidence.write(context);

    assertThat(file.path()).isEqualTo("evidence.json");
    assertThat(file.mediaType()).isEqualTo("application/json");
    assertThat(file.role()).isEqualTo(EvidenceRole.LOG);
    assertThat(Files.readString(dir.resolve("evidence.json"), UTF_8))
        .isEqualTo(
            """
            {
              "definition": {
                "id": "https://example.org/defs/sample/evidence/1.0",
                "digest": {
                  "algorithm": "sha-256",
                  "value": "%s"
                }
              },
              "parameters": {
                "list": {
                  "digest": {
                    "algorithm": "sha-256",
                    "value": "00"
                  },
                  "id": "https://example.org/a"
                },
                "z": [
                  1,
                  true,
                  null
                ]
              },
              "counts": {
                "total": 6,
                "met": 2,
                "notAssessable": 1
              },
              "gaps": [
                {
                  "code": "NO_VALUE",
                  "message": "The property has no value.",
                  "count": 2,
                  "occurrences": [
                    {
                      "place": {
                        "file": "data/a.bin",
                        "type": "t",
                        "property": "p",
                        "object": 7
                      }
                    },
                    {
                      "place": {
                        "file": "data/a.bin",
                        "type": "t",
                        "property": "p",
                        "object": 9
                      }
                    }
                  ]
                },
                {
                  "code": "FAR_APART",
                  "message": "The ends at id.1 are apart.",
                  "count": 1,
                  "occurrences": [
                    {
                      "place": {
                        "property": "line",
                        "object": "id.1"
                      },
                      "measured": [
                        {
                          "name": "distance",
                          "value": 15.20,
                          "unit": "m"
                        },
                        {
                          "name": "height",
                          "value": 100,
                          "unit": "m"
                        }
                      ]
                    }
                  ]
                }
              ],
              "gapsOmitted": 0,
              "hints": [
                {
                  "code": "TOO_MANY",
                  "message": "The type t has 3 objects without a value.",
                  "count": 1,
                  "occurrences": [
                    {
                      "place": {
                        "type": "t"
                      }
                    }
                  ]
                }
              ],
              "hintsOmitted": 0,
              "truncated": false
            }
            """
                .formatted(context.definitionRef().digest().value()));
  }

  @Test
  void withoutFindingsAndWithNothingToAssessTheFileStillExists() {
    JsonObject nothing = read(write(new EvidenceWriter(DEFAULTS)));

    assertThat(List.copyOf(nothing.members().keySet()))
        .containsExactly(
            "definition",
            "parameters",
            "counts",
            "gaps",
            "gapsOmitted",
            "hints",
            "hintsOmitted",
            "truncated");
    assertThat(number(nothing, "counts", "total")).isZero();
    assertThat(size(nothing, "gaps")).isZero();
    assertThat(size(nothing, "hints")).isZero();
    assertThat(at(nothing, "truncated").toString()).contains("false");
  }

  @Test
  void hintsChangeNoCount() {
    EvidenceWriter evidence = new EvidenceWriter(DEFAULTS);
    evidence.met();
    EvidenceWriter.Counts before = evidence.counts();
    evidence.hint(noValue(1));

    assertThat(evidence.counts()).isEqualTo(before).isEqualTo(new EvidenceWriter.Counts(1, 1, 0));
    JsonObject json = read(write(evidence));
    assertThat(size(json, "gaps")).isZero();
    assertThat(size(json, "hints")).isEqualTo(1);
  }

  @Test
  void oneOccurrenceCanStandForSeveralGaps() {
    EvidenceWriter evidence = new EvidenceWriter(DEFAULTS);
    evidence.met();
    evidence.gap(noValue(1), 41);

    assertThat(evidence.counts()).isEqualTo(new EvidenceWriter.Counts(42, 1, 0));
    JsonObject json = read(write(evidence));
    assertThat(number(json, "gaps", 0, "count")).isEqualTo(41);
    assertThat(size(json, "gaps", 0, "occurrences")).isEqualTo(1);
    assertThat(at(json, "truncated").toString()).contains("false");
    assertThatThrownBy(() -> evidence.gap(noValue(1), 0))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void beyondTheLimitsOnlyTheFirstAreListedAndTheCountsStayExact() {
    EvidenceWriter evidence = new EvidenceWriter(limits(2, 3));
    for (int round = 0; round < 5; round++) {
      for (int kind = 0; kind < 4; kind++) {
        Finding finding =
            Finding.of(
                Kind.TOO_MANY,
                Place.ofObject(Part.row(round)),
                Part.name("k" + kind),
                Part.number(1));
        evidence.gap(finding);
        evidence.hint(finding);
      }
    }
    evidence.met();

    JsonObject json = read(write(evidence));
    for (String list : List.of("gaps", "hints")) {
      assertThat(size(json, list)).isEqualTo(2);
      assertThat(text(json, list, 0, "message")).contains("type k0 ");
      assertThat(text(json, list, 1, "message")).contains("type k1 ");
      assertThat(number(json, list, 1, "count")).isEqualTo(5);
      assertThat(size(json, list, 1, "occurrences")).isEqualTo(3);
      assertThat(number(json, list, 1, "occurrences", 2, "place", "object")).isEqualTo(2);
      assertThat(number(json, list + "Omitted")).isEqualTo(2);
    }
    assertThat(at(json, "truncated").toString()).contains("true");
    assertThat(number(json, "counts", "total")).isEqualTo(21);
  }

  @Test
  void exactlyAtTheLimitsNothingIsTruncated() {
    EvidenceWriter evidence = new EvidenceWriter(limits(1, 2));
    evidence.gap(noValue(1));
    evidence.gap(noValue(2));

    assertThat(at(read(write(evidence)), "truncated").toString()).contains("false");
  }

  @Test
  void aMillionGapsOfAThousandKindsStayWithinTheLimits() throws IOException {
    EvidenceWriter evidence = new EvidenceWriter(DEFAULTS);
    String file = "f".repeat(256);
    String type = "t".repeat(256);
    String property = "p".repeat(256);
    for (int i = 0; i < 1_000_000; i++) {
      evidence.gap(
          Finding.of(
              Kind.TOO_MANY,
              Place.file(file).type(type).property(property).object(Part.row(i)),
              Part.name("k" + i % 1000),
              Part.number(1)));
    }

    JsonObject json = read(write(evidence));
    assertThat(Files.size(dir.resolve("evidence.json")))
        .isLessThanOrEqualTo(EvidenceWriter.MAX_BYTES);
    int listed = 0;
    for (int group = 0; group < size(json, "gaps"); group++) {
      listed += size(json, "gaps", group, "occurrences");
    }
    assertThat(listed).isEqualTo(10_000);
    assertThat(number(json, "gapsOmitted")).isEqualTo(900);
    assertThat(number(json, "counts", "total")).isEqualTo(1_000_000);
  }

  @Test
  void neverMoreThanTenThousandOccurrencesAndGapsGoBeforeHints() {
    EvidenceWriter evidence = new EvidenceWriter(limits(10_000, 10_000));
    for (int i = 0; i < 9_000; i++) {
      evidence.hint(noValue(i));
    }
    for (int i = 0; i < 2_000; i++) {
      evidence.gap(noValue(i));
    }
    evidence.hint(noValue(1));

    JsonObject json = read(write(evidence));
    assertThat(size(json, "gaps", 0, "occurrences")).isEqualTo(2_000);
    assertThat(size(json, "hints", 0, "occurrences")).isEqualTo(8_000);
    assertThat(number(json, "hints", 0, "occurrences", 7_999, "place", "object")).isEqualTo(7_999);
    assertThat(number(json, "hints", 0, "count")).isEqualTo(9_001);
    assertThat(at(json, "truncated").toString()).contains("true");

    for (int i = 0; i < 9_000; i++) {
      evidence.gap(noValue(i));
    }
    json = read(write(evidence));
    assertThat(size(json, "gaps", 0, "occurrences")).isEqualTo(10_000);
    assertThat(number(json, "gaps", 0, "count")).isEqualTo(11_000);
    assertThat(size(json, "hints", 0, "occurrences")).isZero();
  }

  @Test
  void namesThatNeedManyBytesDoNotExceedTheLargestFile() throws IOException {
    EvidenceWriter evidence = new EvidenceWriter(limits(10_000, 10_000));
    String wide = "\u0001".repeat(250);
    for (int i = 0; i < 10_000; i++) {
      evidence.gap(
          Finding.of(
              Kind.TOO_MANY,
              Place.file(wide).type(wide).property(wide),
              Part.name(i + wide),
              Part.number(i)));
      evidence.hint(Finding.of(Kind.TOO_MANY, Place.ofType(wide), Part.name(wide), Part.number(i)));
    }

    JsonObject json = read(write(evidence));
    assertThat(Files.size(dir.resolve("evidence.json")))
        .isLessThanOrEqualTo(EvidenceWriter.MAX_BYTES)
        .isGreaterThan(EvidenceWriter.MAX_BYTES - 256 * 1024);
    assertThat(size(json, "gaps") + number(json, "gapsOmitted")).isEqualTo(10_000);
    // the groups of the gaps come first; only what is left goes to the hints
    assertThat(number(json, "hintsOmitted")).isGreaterThan(9_000);
    assertThat(size(json, "hints") + number(json, "hintsOmitted")).isEqualTo(10_000);
    assertThat(at(json, "truncated").toString()).contains("true");
    assertThat(number(json, "counts", "total")).isEqualTo(10_000);
  }

  @Test
  void occurrencesThatDoNotFitAreLeftOut() throws IOException {
    EvidenceWriter evidence = new EvidenceWriter(limits(1, 10_000));
    String wide = "\u0001".repeat(256);
    for (int i = 0; i < 10_000; i++) {
      evidence.gap(Finding.of(Kind.NO_VALUE, Place.file(wide).type(wide).property(wide)));
    }

    JsonObject json = read(write(evidence));
    assertThat(Files.size(dir.resolve("evidence.json")))
        .isLessThanOrEqualTo(EvidenceWriter.MAX_BYTES)
        .isGreaterThan(EvidenceWriter.MAX_BYTES - 8192);
    assertThat(number(json, "gaps", 0, "count")).isEqualTo(10_000);
    assertThat(number(json, "gapsOmitted")).isZero();
    assertThat(at(json, "truncated").toString()).contains("true");
  }

  @Test
  void languageTimeZoneAndLineEndingOfTheSystemChangeNothing() {
    String expected = write(sample());
    Locale locale = Locale.getDefault();
    TimeZone zone = TimeZone.getDefault();
    String line = System.lineSeparator();
    try {
      Locale.setDefault(Locale.forLanguageTag("ar-EG-u-nu-arab"));
      TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Auckland"));
      System.setProperty("line.separator", "\r\n");
      assertThat(write(sample())).isEqualTo(expected);
      Locale.setDefault(Locale.forLanguageTag("tr-TR"));
      assertThat(write(sample())).isEqualTo(expected);
    } finally {
      Locale.setDefault(locale);
      TimeZone.setDefault(zone);
      System.setProperty("line.separator", line);
    }
    assertThat(expected).doesNotContain("\r");
  }

  private static EvidenceWriter sample() {
    EvidenceWriter evidence = new EvidenceWriter(DEFAULTS);
    for (int i = 0; i < 1234; i++) {
      evidence.gap(
          Finding.of(
                  Kind.FAR_APART, Place.file("i\u0001I.bin").object(Part.row(i)), Part.row(i % 120))
              .measured(new BigDecimal("1234.5"), BigDecimal.ONE));
    }
    return evidence;
  }

  @Test
  void namesAreValidJsonAndUnchangedForAReader() {
    String name = "a\"b\\c\n\r\t\u0000\u001f\u2028 é 道 \uD83D\uDEE3";
    EvidenceWriter evidence = new EvidenceWriter(DEFAULTS);
    evidence.gap(
        Finding.of(
            Kind.TOO_MANY,
            Place.file(name).type(name).property(name).object(Part.id(name)),
            Part.name(name),
            Part.number(1)));

    JsonObject json = read(write(evidence));
    for (String member : List.of("file", "type", "property", "object")) {
      assertThat(text(json, "gaps", 0, "occurrences", 0, "place", member)).isEqualTo(name);
    }
    assertThat(text(json, "gaps", 0, "message"))
        .isEqualTo("The type " + name + " has 1 objects without a value.");
  }

  @Test
  void aNameWithAPlaceForAPartIsNotFilledAgain() {
    assertThat(
            Finding.of(
                    Kind.TOO_MANY, Place.ofType("t"), Part.name("{number} $1 \\1"), Part.number(2))
                .message())
        .isEqualTo("The type {number} $1 \\1 has 2 objects without a value.");
  }

  @Test
  void longNamesAreCutAtWholeCharacters() {
    assertThat(Part.name("x".repeat(256)).text()).isEqualTo("x".repeat(256));
    assertThat(Part.name("x".repeat(257)).text()).isEqualTo("x".repeat(255) + "…");
    assertThat(Part.id("\uD83D\uDEE3".repeat(300)).text())
        .isEqualTo("\uD83D\uDEE3".repeat(255) + "…");
  }

  @Test
  void aFindingMustFitItsKind() {
    Place place = Place.ofType("t");
    List<Finding> wrong = new ArrayList<>();
    wrong.add(Finding.of(Kind.TOO_MANY, place, Part.name("t")));
    wrong.add(Finding.of(Kind.TOO_MANY, place, Part.number(1), Part.name("t")));
    wrong.add(Finding.of(Kind.NO_VALUE, place, Part.name("t")));
    wrong.add(Finding.of(Kind.FAR_APART, place, Part.row(1)));
    wrong.add(Finding.of(Kind.NO_VALUE, place).measured(BigDecimal.ONE));
    wrong.add(Finding.of(Kind.notACode, place));
    EvidenceWriter evidence = new EvidenceWriter(DEFAULTS);
    for (Finding finding : wrong) {
      assertThatThrownBy(() -> evidence.gap(finding)).isInstanceOf(IllegalArgumentException.class);
    }
    assertThat(evidence.counts().total()).isZero();
  }

  private enum Shared implements FindingKind {
    FIRST_RULE("The first rule is expected, as at {pointer}."),
    SECOND_RULE("The second rule is expected.");

    private final String message;

    Shared(String message) {
      this.message = message;
    }

    @Override
    public String code() {
      return "RULE_BROKEN";
    }

    @Override
    public String message() {
      return message;
    }
  }

  @Test
  void aPlaceInADescriptionIsAPointerOrAPosition() {
    Place file = Place.file("dataset-description.json");
    String pointer = "/a~1b/" + "x".repeat(5000);
    EvidenceWriter evidence = new EvidenceWriter(DEFAULTS);
    evidence.gap(Finding.of(Shared.FIRST_RULE, file.pointer("/a/0"), Part.pointer("/b")));
    evidence.gap(Finding.of(Shared.SECOND_RULE, file.position(3, 14)));
    evidence.gap(Finding.of(Shared.SECOND_RULE, file.pointer(pointer)));

    JsonObject json = read(write(evidence));

    assertThat(text(json, "gaps", 0, "code")).isEqualTo("RULE_BROKEN");
    assertThat(text(json, "gaps", 0, "message")).isEqualTo("The first rule is expected, as at /b.");
    assertThat(text(json, "gaps", 0, "occurrences", 0, "place", "pointer")).isEqualTo("/a/0");
    assertThat(text(json, "gaps", 1, "code")).isEqualTo("RULE_BROKEN");
    assertThat(number(json, "gaps", 1, "occurrences", 0, "place", "line")).isEqualTo(3);
    assertThat(number(json, "gaps", 1, "occurrences", 0, "place", "column")).isEqualTo(14);
    assertThat(text(json, "gaps", 1, "occurrences", 1, "place", "pointer"))
        .hasSize(Part.MAX_POINTER_LENGTH)
        .startsWith("/a~1b/x")
        .endsWith("…");
  }

  @Test
  void aFileIsACleanRelativePath() {
    for (String path : List.of("", "/a", "a//b", "a/", "./a", "a/../b", "..")) {
      assertThatThrownBy(() -> Place.file(path)).isInstanceOf(IllegalArgumentException.class);
    }
  }

  @Test
  void aNumberDoesNotFillTheEvidenceWithDigits() {
    for (String number : List.of("1E+1000000", "1E-1000000", "1".repeat(41))) {
      assertThatThrownBy(() -> Part.number(new BigDecimal(number)))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessageNotContaining("1E");
    }
  }

  @Test
  void limitsAreWholeNumbersFromOneToTenThousand() {
    assertThat(DEFAULTS).isEqualTo(limits(100, 100));
    assertThat(EvidenceLimits.read(read("{}"))).contains(DEFAULTS);
    assertThat(EvidenceLimits.read(read("{\"maxGroups\": 1, \"maxOccurrencesPerGroup\": 10000}")))
        .contains(limits(1, 10_000));
    for (String value : List.of("0", "-1", "10001", "1.5", "1e2", "\"5\"", "null", "99999999999")) {
      assertThat(EvidenceLimits.read(read("{\"maxGroups\": " + value + "}"))).isEmpty();
      assertThat(EvidenceLimits.read(read("{\"maxOccurrencesPerGroup\": " + value + "}")))
          .isEmpty();
    }
    assertThat(EvidenceLimits.read(read("{\"maxGroup\": 5}"))).isEmpty();
    assertThatThrownBy(() -> limits(0, 1)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> limits(1, 10_001)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void anInvalidConfigurationGivesAResultWithoutValue() {
    CheckResult test = EvidenceLimits.invalidConfiguration(context());
    CheckResult measurement =
        EvidenceLimits.invalidConfiguration(context(dir, "measurement", "{}"));

    assertThat(((CheckResult.Test) test).outcome()).isEqualTo(Outcome.CANT_TELL);
    assertThat(((CheckResult.Measurement) measurement).value()).isNull();
    assertThat(test.limitations()).containsExactly("CHECK_CONFIGURATION_INVALID");
    assertThat(measurement.limitations()).containsExactly("CHECK_CONFIGURATION_INVALID");
  }

  @Test
  void anOutputFolderThatCannotBeWrittenFails() {
    CheckContext missing = context(dir.resolve("missing"), "test", "{}");

    assertThatThrownBy(() -> new EvidenceWriter(DEFAULTS).write(missing))
        .isInstanceOf(IOException.class);
    assertThat(dir.resolve("missing")).doesNotExist();
  }

  @Test
  void leftOutGroupsAreCountedOnce() {
    DistinctKeys keys = new DistinctKeys();
    for (int round = 0; round < 2; round++) {
      keys.addHash(0);
      for (int i = 0; i < 1000; i++) {
        keys.add("key " + i);
      }
    }
    assertThat(keys.size()).isEqualTo(1001);
  }

  /** PROJ-6 AC-5: one occurrence may stand for many, and the counts still add up. */
  @Test
  void aGapOfManyIsOneOccurrence() {
    EvidenceWriter evidence = new EvidenceWriter(new EvidenceLimits(1, 1));
    evidence.met(3);
    evidence.gap(Finding.of(Kind.NO_VALUE, Place.ofType("a")), 5);
    evidence.gap(Finding.of(Kind.NO_VALUE, Place.ofType("b")), 2);
    // a group that is not listed
    evidence.gap(Finding.of(Kind.TOO_MANY, Place.ofType("b"), Part.name("b"), Part.number(4)), 4);

    assertThat(evidence.counts()).isEqualTo(new EvidenceWriter.Counts(14, 3, 0));
    assertThat(write(evidence).replaceAll("\\s", ""))
        .contains("\"count\":7,\"occurrences\":[{\"place\":{\"type\":\"a\"}}]")
        .contains("\"gapsOmitted\":1");
    assertThatThrownBy(() -> evidence.gap(Finding.of(Kind.NO_VALUE, Place.ofType("a")), 0))
        .isInstanceOf(IllegalArgumentException.class);
  }

  /** PROJ-6 AC-4: cut off, never rounded up to a full score. */
  @Test
  void theShareOfWhatIsMet() {
    assertThat(new EvidenceWriter.Counts(3, 2, 0).share()).isEqualTo("0.666666666666");
    assertThat(new EvidenceWriter.Counts(20, 20, 0).share()).isEqualTo("1");
    assertThat(new EvidenceWriter.Counts(20, 0, 20).share()).isEqualTo("0");
    assertThat(new EvidenceWriter.Counts(10_000_000_000_000L, 9_999_999_999_999L, 0).share())
        .isEqualTo("0.999999999999");
    assertThatThrownBy(() -> new EvidenceWriter.Counts(0, 0, 0).share())
        .isInstanceOf(IllegalStateException.class);
  }
}
