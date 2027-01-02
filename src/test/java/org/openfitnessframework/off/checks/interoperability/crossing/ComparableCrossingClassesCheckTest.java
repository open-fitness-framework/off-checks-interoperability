package org.openfitnessframework.off.checks.interoperability.crossing;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.openfitnessframework.off.checks.interoperability.crossing.Crossings.list;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.openfitnessframework.off.checks.interoperability.crossing.Crossings.Given;
import org.openfitnessframework.off.checks.interoperability.crossing.Crossings.Run;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.Data;
import org.openfitnessframework.off.core.canon.Digests;
import org.openfitnessframework.off.core.json.JsonArray;
import org.openfitnessframework.off.core.json.JsonNumber;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.JsonString;
import org.openfitnessframework.off.core.json.JsonValue;
import org.openfitnessframework.off.core.json.OffJson;
import org.openfitnessframework.off.core.model.ArtifactRef;
import org.openfitnessframework.off.core.model.ExecutionStatus;

/** The rules of the check of classes (PROJ-13 AC-1 to AC-10, EC-1 to EC-5). */
class ComparableCrossingClassesCheckTest {

  private static final String HIGH = "http://example.org/codes/high";
  private static final String LOW = "http://example.org/codes/low";

  /** Crossing 1 at the origin. */
  private static final Given ONE = given(list("1", 0, 0));

  @TempDir Path dir;

  private static Given given(String list) {
    return Given.of(list).withModel(Crossings.CLASS_MODEL).withCodeList(Crossings.CODE_LIST);
  }

  private Run run(Given given) {
    return Crossings.run(dir, given);
  }

  /** A dataset whose copy of the model is the pinned one. */
  private void network(String name, String... links) {
    described(name, Crossings.CLASS_MODEL, Crossings.classEntry("a.gml", "t:T"), links);
  }

  private void described(String name, String model, String entry, String... links) {
    Path folder = dir.resolve(name);
    Crossings.network(folder, links);
    Data.write(folder.resolve("m.json"), model);
    Data.description(folder, entry);
  }

  /** A link with values of its class. */
  private static String link(
      String id, double east, double north, double east2, double north2, String... codes) {
    return joined(id, "#" + id + "1", "#" + id + "2", east, north, east2, north2, codes);
  }

  private static String joined(
      String id,
      String from,
      String to,
      double east,
      double north,
      double east2,
      double north2,
      String... codes) {
    StringBuilder classes = new StringBuilder();
    for (String code : codes) {
      classes.append("<t:c>").append(code).append("</t:c>");
    }
    return Crossings.link(id, from, to, east, north, east2, north2)
        .replace("</t:T>", classes + "</t:T>");
  }

  private static String north(String... codes) {
    return link("n", 0, 5_000, 0, 0, codes);
  }

  private static String south(String... codes) {
    return link("s", 0, 0, 0, -5_000, codes);
  }

  private static Map<String, String> details(int comparable, int all, int equal) {
    return Map.of(
        "comparableCrossings", Integer.toString(comparable),
        "crossings", Integer.toString(all),
        "equalClassCrossings", Integer.toString(equal));
  }

  private static JsonObject counts(Run run) {
    JsonObject evidence = (JsonObject) OffJson.parse(run.evidence().getBytes(UTF_8)).value();
    return (JsonObject) Objects.requireNonNull(evidence.members().get("counts"));
  }

  private static JsonObject counts(int total, int met) {
    return new JsonObject(
        Map.of(
            "total", new JsonNumber(Integer.toString(total)),
            "met", new JsonNumber(Integer.toString(met)),
            "notAssessable", new JsonNumber("0")));
  }

  /** AC-5, AC-6, AC-7: by itself or through the description, and not necessarily the same. */
  @Test
  void classesWithASharedMeaningAreComparable() {
    network("one", north("1"));
    network("two", south(HIGH));
    Run equal = run(ONE);
    assertThat(equal.status()).isEqualTo(ExecutionStatus.COMPLETED);
    assertThat(equal.value()).isEqualTo("1");
    assertThat(equal.details()).isEqualTo(details(1, 1, 1));
    assertThat(equal.gaps()).isEmpty();
    assertThat(equal.hints()).isEmpty();

    network("two", south(LOW));
    Run different = run(ONE);
    assertThat(different.value()).isEqualTo("1");
    assertThat(different.details()).isEqualTo(details(1, 1, 0));
    assertThat(different.gaps()).isEmpty();
    // AC-9: both codes in the order of the folders
    assertThat(different.hints())
        .containsExactly(
            "CLASS_DIFFERS 1 | one one/a.gml t:T n is "
                + HIGH
                + " | two two/a.gml t:T s is "
                + LOW);
    assertThat(different.evidence()).contains("rank within each network", "is no mistake");
  }

  /** AC-4: how far the ends are apart does not matter. */
  @Test
  void theDistanceDoesNotMatter() {
    network("one", link("n", 0, 5_000, 0, 49, "1"));
    network("two", link("s", 0, -49, 0, -5_000, "1"));
    assertThat(run(ONE).value()).isEqualTo("1");
  }

  /** AC-7, AC-8, EC-1: the evidence counts gaps, value and details count crossings. */
  @Test
  void twoCausesAtOneCrossingAreTwoGaps() {
    network(
        "one",
        joined("a", "#1", "#2", 0, 0, 900, 0, "x"),
        joined("b", "#2", "#3", 900, 0, 900, 900, "1"));
    network(
        "two",
        joined("c", "#1", "#2", 0, 0, 900, 0, "y"),
        joined("d", "#2", "#3", 900, 0, 900, 900, "1"));
    Run run = run(given(list("1", 0, 0, "2", 900, 900)));
    assertThat(run.value()).isEqualTo("0.5");
    assertThat(run.details()).isEqualTo(details(1, 2, 1));
    assertThat(run.gaps())
        .containsExactly(
            "CLASS_NOT_EXPLAINED 1 | one one/a.gml t:T a code x",
            "CLASS_NOT_EXPLAINED 1 | two two/a.gml t:T c code y");
    assertThat(counts(run)).isEqualTo(counts(3, 1));
  }

  /** AC-8, EC-3. */
  @Test
  void aMissingRoadAndAClassWithoutMeaningAreBothListed() {
    network("one", north("x"));
    network("two", link("s", 0, -51, 0, -5_000, "1"));
    Run run = run(ONE);
    assertThat(run.value()).isEqualTo("0");
    assertThat(run.gaps())
        .containsExactly(
            "CLASS_NOT_EXPLAINED 1 | one one/a.gml t:T n code x", "ROAD_MISSING 1 | two");
    assertThat(run.evidence()).contains("at most 50 m");

    // nothing else is a cause
    network("one", north("1"));
    assertThat(run(ONE).gaps()).containsExactly("ROAD_MISSING 1 | two");
    network("one", link("n", 0, 5_000, 0, 51, "1"));
    assertThat(run(ONE).gaps()).containsExactly("ROAD_MISSING 1 | one", "ROAD_MISSING 1 | two");
  }

  /** AC-8: no value, an empty one, and several different ones on the link itself. */
  @Test
  void aLinkWithoutOneClassIsNamed() {
    network("two", south("1"));
    for (String[] codes : new String[][] {{}, {""}, {"1", LOW}}) {
      network("one", north(codes));
      Run run = run(ONE);
      assertThat(run.value()).isEqualTo("0");
      assertThat(run.gaps()).containsExactly("CLASS_MISSING 1 | one one/a.gml t:T n");
    }
    network("one", north("1", "1"));
    assertThat(run(ONE).value()).isEqualTo("1");

    // the description does not say where the class is
    described("one", Crossings.CLASS_MODEL, Crossings.entry("a.gml", "t:T"), north("1"));
    assertThat(run(ONE).gaps()).containsExactly("CLASS_MISSING 1 | one one/a.gml t:T n");
  }

  /** EC-2. */
  @Test
  void differentClassesThroughLinkedObjectsAreNone() {
    String entry =
        Crossings.classEntry("a.gml", "t:T")
            .replace(
                "\"t:c\",",
                "\"t:c\", \"linked\": { \"file\": \"a.gml\", \"source\": \"t:E\","
                    + " \"via\": \"t:of\" },");
    String first = "<t:E gml:id='e1'><t:of xlink:href='#n'/><t:c>1</t:c></t:E>";
    described("one", Crossings.CLASS_MODEL, entry, north(), first);
    network("two", south("1"));
    assertThat(run(ONE).value()).isEqualTo("1");

    described("one", Crossings.CLASS_MODEL, entry, north(), first, first.replace(">1<", ">2<"));
    Run run = run(ONE);
    assertThat(run.gaps()).containsExactly("CLASS_MISSING 1 | one one/a.gml t:T n");
    assertThat(run.hints()).containsExactly("LINK_AMBIGUOUS one/a.gml t:T p6 = 1");
  }

  /** AC-5, EC-4: what only the copy next to the data lists has no shared meaning. */
  @Test
  void thePinnedModelDecides() {
    network("two", south("1"));
    String copy =
        Crossings.CLASS_MODEL.replace(
            "\"oneOf\": [", "\"oneOf\": [ { \"const\": \"own\", \"title\": \"Own\" },");
    String entry =
        Crossings.classEntry("a.gml", "t:T")
            .replace("\"high\" }", "\"high\", \"2\": \"own\", \"low\": \"\" }");
    for (String code : List.of("2", "own", "low", "high")) {
      described("one", copy, entry, north(code));
      assertThat(run(ONE).gaps())
          .containsExactly("CLASS_NOT_EXPLAINED 1 | one one/a.gml t:T n code " + code);
    }
    described("one", copy, entry, north("1"));
    assertThat(run(ONE).value()).isEqualTo("1");

    // a copy that calls it a text, or lists only the short codes, changes nothing
    described(
        "one", Crossings.CLASS_MODEL.replace("http://example.org/codes/", ""), entry(), north("1"));
    assertThat(run(ONE).details()).isEqualTo(details(1, 1, 1));
    String text = Crossings.MODEL.replace("\"p1\":", "\"p6\": { \"type\": \"string\" }, \"p1\":");
    String unmapped = entry().replace(", \"codes\": { \"1\": \"high\" }", "");
    described("one", text, unmapped, north(HIGH));
    assertThat(run(ONE).details()).isEqualTo(details(1, 1, 1));
    described("one", text, unmapped, north("x"));
    assertThat(run(ONE).gaps())
        .containsExactly("CLASS_NOT_EXPLAINED 1 | one one/a.gml t:T n code x");
  }

  private static String entry() {
    return Crossings.classEntry("a.gml", "t:T");
  }

  /** AC-5: the mapping of a code that is listed itself counts. */
  @Test
  void theMappingComesFirst() {
    described(
        "one", Crossings.CLASS_MODEL, entry().replace("\"1\":", "\"" + HIGH + "\":"), north(HIGH));
    described(
        "two",
        Crossings.CLASS_MODEL,
        entry().replace("\"1\": \"high\"", "\"" + HIGH + "\": \"low\""),
        south(HIGH));
    assertThat(run(ONE).details()).isEqualTo(details(1, 1, 0));
  }

  /** The pinned model also says which codes stand for nothing. */
  @Test
  void aCodeForNothingIsNoClass() {
    Given given =
        ONE.withModel(
            Crossings.CLASS_MODEL.replace(
                "\"oneOf\": [", "\"x-ogc-nullValues\": [\"" + LOW + "\", \"-\"], \"oneOf\": ["));
    network("one", north(LOW));
    network("two", south("-"));
    assertThat(run(given).gaps())
        .containsExactly(
            "CLASS_MISSING 1 | one one/a.gml t:T n", "CLASS_MISSING 1 | two two/a.gml t:T s");
  }

  /** EC-5 and AC-9: cut as in PROJ-8. */
  @Test
  void longCodesAreCut() {
    network("one", north("x".repeat(51)));
    network("two", south("http://example.org/" + "y".repeat(60)));
    assertThat(run(ONE).gaps())
        .containsExactly(
            "CLASS_NOT_EXPLAINED 1 | one one/a.gml t:T n code " + "x".repeat(49) + "…",
            "CLASS_NOT_EXPLAINED 1 | two two/a.gml t:T s code …" + "y".repeat(49));

    String model = Crossings.CLASS_MODEL.replace("codes/low", "codes/" + "l".repeat(60) + "/low");
    described("one", model, entry(), north("1"));
    described("two", model, entry(), south(LOW.replace("low", "l".repeat(60) + "/low")));
    assertThat(run(ONE.withModel(model)).hints().getFirst())
        .contains(" is " + HIGH + " |")
        .endsWith(" is …" + "l".repeat(45) + "/low");
  }

  /** AC-4: of two links on each side the nearest pair on both main networks. */
  @Test
  void theLinksOfTheNearestPairAreCompared() {
    network(
        "one",
        joined("n1", "#1", "#2", -10, 3, 0, 500, "x"),
        joined("n2", "#2", "#3", 0, 500, 10, 8, "1"),
        link("lost", 10, 0, 10, 400, "y"));
    network(
        "two",
        joined("s1", "#1", "#2", -10, -30, 0, -500, "x"),
        joined("s2", "#2", "#3", 0, -500, 10, 0, "1"));
    assertThat(run(ONE).value()).isEqualTo("1");
  }

  /** AC-4: without such a pair, each side has its nearest end, on the main network if possible. */
  @Test
  void withoutAPairOnBothMainNetworksTheNearestEndsCount() {
    network(
        "one",
        link("far", 0, 20, 0, 100, "a"),
        link("near", 0, 10, 0, 100, "b"),
        joined("m1", "#1", "#2", 0, 300, 0, 400, "1"),
        joined("m2", "#2", "#3", 0, 400, 0, 500, "1"));
    network(
        "two",
        link("lost", 0, 0, 0, -100, "c"),
        joined("m1", "#1", "#2", 0, -30, 0, -400, "d"),
        joined("m2", "#2", "#3", 0, -400, 0, -20, "e"));
    Run run = run(ONE);
    assertThat(run.gaps())
        .containsExactly(
            "CLASS_NOT_EXPLAINED 1 | one one/a.gml t:T near code b",
            "CLASS_NOT_EXPLAINED 1 | two two/a.gml t:T m2 code e");
    assertThat(run.hints()).containsExactly("SEPARATE_PARTS one = 2", "SEPARATE_PARTS two = 1");
  }

  /** Both networks are alike. */
  @Test
  void theOrderOfTheFoldersChangesOnlyTheOrder() {
    network("one", north("1"));
    network("two", south(LOW));
    String hint = run(ONE).hints().getFirst();
    network("one", south(LOW));
    network("two", north("1"));
    Run swapped = run(ONE);
    assertThat(swapped.value()).isEqualTo("1");
    assertThat(swapped.hints())
        .containsExactly(
            hint.replaceAll(
                "one one/a.gml (.*) . two two/a.gml (.*)", "one one/a.gml $2 | two two/a.gml $1"));
  }

  /** AC-2. */
  @Test
  void theModelMustHaveOnePropertyWithTheCodeList() {
    network("one", north("1"));
    network("two", south("1"));
    for (String same : List.of("https://example.org/codes", "HTTP://example.org/codes")) {
      assertThat(run(ONE.withCodeList(same)).value()).isEqualTo("1");
    }
    String model = Crossings.CLASS_MODEL;
    String secure =
        model.replace("\"x-ogc-codelistUri\": \"http:", "\"x-ogc-codelistUri\": \"https:");
    assertThat(run(ONE.withModel(secure)).status()).isEqualTo(ExecutionStatus.COMPLETED);
    for (Given given :
        List.of(
            ONE.withCodeList("http://example.org/code"),
            ONE.withCodeList("http://example.org/codes/"),
            ONE.withModel(model.replace("/others", "/codes")),
            ONE.withModel(model.replace("\"enum\": [\"x\"]", "\"title\": \"X\""))
                .withCodeList("http://example.org/others"),
            ONE.withModel(model.replace("primary-geometry", "secondary-geometry")),
            ONE.withModel("{}"))) {
      Run run = run(given);
      inconclusive(run, "MODEL_UNUSABLE");
      assertThat(run.gaps()).containsExactly("MODEL_UNUSABLE https://example.org/m");
    }
  }

  private static void inconclusive(Run run, String limitation) {
    assertThat(run.status()).isEqualTo(ExecutionStatus.INCONCLUSIVE);
    assertThat(run.value()).isNull();
    assertThat(run.limitations()).containsExactly(limitation);
  }

  /** AC-3: the same answers as the check of connected crossings. */
  @Test
  void whatCannotBeUsedGivesTheAnswersOfConnectedCrossings() {
    network("one", north("1"));
    Run alone = run(ONE);
    assertThat(alone.status()).isEqualTo(ExecutionStatus.INAPPLICABLE);
    assertThat(alone.value()).isNull();
    assertThat(alone.limitations()).containsExactly("TWO_NETWORKS_NEEDED");
    assertThat(alone.details()).isEqualTo(details(0, 0, 0));
    assertThat(alone.hints()).containsExactly("NETWORKS_FOUND https://example.org/m = 1");

    network("two", south("1").replace("4258", "5514"));
    Run unsupported = run(ONE);
    inconclusive(unsupported, "REFERENCE_SYSTEM_NOT_SUPPORTED");
    assertThat(unsupported.gaps())
        .containsExactly("REFERENCE_SYSTEM_NOT_SUPPORTED two two/a.gml t:T = 1");

    inconclusive(run(given("{}")), "CROSSINGS_UNUSABLE");
    Data.write(dir.resolve("two/a.gml"), "<");
    inconclusive(run(ONE), "DATASET_UNREADABLE");
  }

  /** AC-1. */
  @Test
  void theParametersAreExactlyThoseOfTheDefinition() throws Exception {
    JsonObject definition = definition();
    JsonObject schema = (JsonObject) definition.members().get("parameterSchema");
    JsonObject properties = (JsonObject) Objects.requireNonNull(schema).members().get("properties");
    assertThat(Objects.requireNonNull(properties).members())
        .containsOnlyKeys("crossings", "links", "searchRadiusMetres", "codeList");
    assertThat(((JsonArray) Objects.requireNonNull(schema.members().get("required"))).elements())
        .hasSize(4);

    byte[] empty = new byte[0];
    Map<String, JsonValue> valid =
        Map.of(
            "crossings",
            new ArtifactRef(Crossings.LIST_ID, Digests.sha256(empty)).toJson(),
            "links",
            new ArtifactRef(Crossings.MODEL_ID, Digests.sha256(empty)).toJson(),
            "searchRadiusMetres",
            new JsonNumber("50"),
            "codeList",
            new JsonString(Crossings.CODE_LIST));
    inconclusive(Crossings.run(dir, new JsonObject(valid), Map.of()), "CROSSINGS_UNUSABLE");
    for (Map<String, JsonValue> change :
        List.<Map<String, JsonValue>>of(
            Map.of("toleranceMetres", new JsonNumber("5")),
            Map.of("searchRadiusMetres", new JsonNumber("0")),
            Map.of("links", new JsonString("x")),
            Map.of("codeList", new JsonString("")),
            Map.of("codeList", new JsonNumber("1")))) {
      Map<String, JsonValue> members = new HashMap<>(valid);
      members.putAll(change);
      Run run = Crossings.run(dir, new JsonObject(members), Map.of());
      assertThat(run.status()).isEqualTo(ExecutionStatus.ERROR);
      assertThat(run.limitations()).containsExactly("PARAMETERS_INVALID");
    }
  }

  private static JsonObject definition() throws Exception {
    ComparableCrossingClassesCheck check = new ComparableCrossingClassesCheck();
    try (var document =
        Objects.requireNonNull(check.openDefinition(check.definitions().iterator().next()))) {
      return (JsonObject) OffJson.parse(document.readAllBytes()).value();
    }
  }

  /** AC-1, AC-10, and option A of the issue. */
  @ParameterizedTest
  @ValueSource(
      strings = {
        "equal classes do not mean equal links",
        "the check does not judge differences",
        "total can be larger than the number of crossings",
        "The value and the details count crossings",
      })
  void theDefinitionSays(String sentence) throws Exception {
    JsonString text =
        (JsonString) Objects.requireNonNull(definition().members().get("interpretation"));
    assertThat(text.value())
        .contains(sentence)
        .doesNotContainPattern("(?i)inspire|road(?<!ROAD)|transport|auria|borea");
  }
}
