package org.openfitnessframework.off.checks.interoperability.crossing;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.openfitnessframework.off.checks.interoperability.crossing.Crossings.link;
import static org.openfitnessframework.off.checks.interoperability.crossing.Crossings.list;
import static org.openfitnessframework.off.checks.interoperability.crossing.Crossings.network;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.openfitnessframework.off.checks.interoperability.crossing.Crossings.Given;
import org.openfitnessframework.off.checks.interoperability.crossing.Crossings.Run;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.Data;
import org.openfitnessframework.off.core.canon.Digests;
import org.openfitnessframework.off.core.json.JsonNumber;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.JsonString;
import org.openfitnessframework.off.core.json.JsonValue;
import org.openfitnessframework.off.core.model.ArtifactRef;
import org.openfitnessframework.off.core.model.ExecutionStatus;

/** The rules of the check (PROJ-12 AC-4 to AC-14, AC-18, EC-1 to EC-7). */
class ConnectedCrossingsCheckTest {

  @TempDir Path dir;

  /** Crossing 1 at the origin. */
  private static final Given ONE = Given.of(list("1", 0, 0));

  private Run run(Given given) {
    return Crossings.run(dir, given);
  }

  private void one(String... links) {
    network(dir.resolve("one"), links);
  }

  private void two(String... links) {
    network(dir.resolve("two"), links);
  }

  /** A single link that ends so many metres north of the origin. */
  private static String fromNorth(double metres) {
    return link("n", "#N1", "#N2", 0, 5_000, 0, metres);
  }

  /** A single link that ends so many metres south of the origin. */
  private static String fromSouth(double metres) {
    return link("s", "#S1", "#S2", 0, -metres, 0, -5_000);
  }

  private void inconclusive(Run run, String limitation) {
    assertThat(run.status()).isEqualTo(ExecutionStatus.INCONCLUSIVE);
    assertThat(run.value()).isNull();
    assertThat(run.limitations()).containsExactly(limitation);
  }

  @Test
  void endsAtMostTheToleranceApartAreConnected() {
    one(fromNorth(2));
    two(fromSouth(2));
    Run run = run(ONE);
    assertThat(run.status()).isEqualTo(ExecutionStatus.COMPLETED);
    assertThat(run.value()).isEqualTo("1");
    assertThat(run.details()).isEqualTo(Map.of("connectedCrossings", "1", "crossings", "1"));
    assertThat(run.gaps()).isEmpty();
    assertThat(run.hints()).isEmpty();
  }

  /** AC-9 and EC-3: the distance of the ends counts, and the tolerance itself is enough. */
  @ParameterizedTest
  @CsvSource({
    "2.5, 2.5, ",
    "30, -25, ",
    "2.5, 2.502, TOO_FAR_APART 1 | one one/a.gml t:T n | two two/a.gml t:T s = 5.01",
    "10, 10.123, TOO_FAR_APART 1 | one one/a.gml t:T n | two two/a.gml t:T s = 20.12"
  })
  void theDistanceOfTheEndsDecides(double north, double south, String gap) {
    one(fromNorth(north));
    two(fromSouth(south));
    assertThat(run(ONE).gaps()).isEqualTo(gap == null ? List.of() : List.of(gap));
  }

  /** AC-8: the radius itself is enough; an end farther away is none. */
  @Test
  void anEndOutsideTheRadiusIsMissing() {
    one(fromNorth(50));
    two(fromSouth(50.1));
    assertThat(run(ONE).gaps()).containsExactly("ROAD_MISSING 1 | two");
    assertThat(run(ONE.with(5, 49)).gaps()).containsExactly("ROAD_MISSING 1 | one | two");
    assertThat(run(ONE.with(100, 1000)).gaps())
        .containsExactly("TOO_FAR_APART 1 | one one/a.gml t:T n | two two/a.gml t:T s = 100.10");
  }

  /** AC-8 and EC-6. */
  @Test
  void anEndBelongsToTheNearestCrossing() {
    one(fromNorth(0), link("n2", "#N1", "#N3", 0, 5_000, 30, 0));
    two(fromSouth(0), link("s2", "#S2", "#S3", 0, -5_000, 30, 0));
    Run run = run(Given.of(list("far", 0, 20, "1", 0, 0, "twin", 0, 0, "2", 30, 0)));
    assertThat(run.value()).isEqualTo("0.5");
    assertThat(run.gaps())
        .containsExactly("ROAD_MISSING far | one | two", "ROAD_MISSING twin | one | two");
  }

  /** AC-7, AC-11, AC-13: main network and separate parts. */
  @Test
  void aRoadThatLeadsNowhereDoesNotCount() {
    one(
        link("lost", "#L1", "#L2", 0, 1, 0, 100),
        link("lost2", "#L2", "#L3", 0, 100, 0, 200),
        link("n1", "#N1", "#N2", 0, 300, 0, 400),
        link("n2", "#N2", "#N3", 0, 400, 0, 500),
        link("n3", "#N3", "#N4", 0, 500, 0, 600),
        link("x", "#X1", "#X2", 900, 300, 900, 400));
    two(fromSouth(0));
    Run run = run(ONE);
    assertThat(run.value()).isEqualTo("0");
    assertThat(run.gaps()).containsExactly("NOT_ON_MAIN_NETWORK 1 | one one/a.gml t:T lost of 2");
    assertThat(run.hints()).containsExactly("SEPARATE_PARTS one = 2");

    // the nearest link of the part that is not connected, and both sides in one gap
    two(
        link("s1", "#S1", "#S2", 0, -300, 0, -400),
        link("s2", "#S2", "#S3", 0, -400, 0, -500),
        link("far", "#F1", "#F2", 0, -20, 0, -100),
        link("near", "#F3", "#F4", 0, -10, 0, -100));
    assertThat(run(ONE).gaps())
        .containsExactly(
            "NOT_ON_MAIN_NETWORK 1 | one one/a.gml t:T lost of 2 | two two/a.gml t:T near of 1");

    // a missing road comes first
    two(link("s1", "#S1", "#S2", 0, -300, 0, -400));
    assertThat(run(ONE).gaps()).containsExactly("ROAD_MISSING 1 | two");
  }

  /** AC-7: of several parts with the same number of links, the one with the first link. */
  @Test
  void theFirstLinkDecidesBetweenEqualParts() {
    String atCrossing = link("a", "#A1", "#A2", 0, 0, 0, 100);
    String elsewhere = link("b", "#B1", "#B2", 500, 0, 500, 100);
    two(fromSouth(0));
    one(atCrossing, elsewhere);
    assertThat(run(ONE).value()).isEqualTo("1");
    one(elsewhere, atCrossing);
    assertThat(run(ONE).gaps()).containsExactly("NOT_ON_MAIN_NETWORK 1 | one one/a.gml t:T a of 1");
  }

  /** AC-7: what a reference names, however it is written and wherever the node is. */
  @Test
  void nodesAreComparedByName() {
    one(
        link("a", "#N1", "nodes.gml#N2", 0, 0, 0, 100),
        link("b", "https://example.org/wfs?ID=N2", "N3", 0, 100, 0, 200),
        link("c", "https://example.org/n.gml#N3", "other.gml#N4", 0, 200, 0, 300),
        link("d", "#N5", "#N6", 900, 0, 900, 100),
        link("e", "#N6", "#N7", 900, 100, 900, 200));
    two(fromSouth(0));
    Run run = run(ONE);
    assertThat(run.value()).isEqualTo("1");
    assertThat(run.hints()).containsExactly("SEPARATE_PARTS one = 1");
  }

  /** EC-1: without a node, a link is connected only through the other one. */
  @Test
  void aLinkWithoutANodeIsConnectedThroughTheOther() {
    one(
        link("a", "", "#N2", 0, 0, 0, 100),
        link("b", "#N2", "", 0, 100, 0, 200),
        link("c", "", "", 900, 100, 900, 200));
    two(fromSouth(0));
    Run run = run(ONE);
    assertThat(run.value()).isEqualTo("1");
    assertThat(run.hints()).containsExactly("SEPARATE_PARTS one = 1");
  }

  /** EC-2: the other end is nearer to the road of the other side, but not to the crossing. */
  @Test
  void ofBothEndsOfALinkTheNearerCounts() {
    one(link("short", "#N1", "#N2", 0, 4, 0, -12));
    two(fromSouth(12));
    assertThat(run(ONE).gaps())
        .containsExactly("TOO_FAR_APART 1 | one one/a.gml t:T short | two two/a.gml t:T s = 16.00");
    one(link("short", "#N1", "#N2", 0, -12, 0, 4));
    assertThat(run(ONE).gaps()).hasSize(1);
    two(fromSouth(0));
    assertThat(run(ONE).value()).isEqualTo("1");
  }

  /** AC-18: two roads of each side, and a nearer one that leads nowhere. */
  @Test
  void theNearestPairOnBothMainNetworksCounts() {
    one(
        link("n1", "#N1", "#N2", -10, 3, 0, 500),
        link("n2", "#N2", "#N3", 0, 500, 10, 8),
        link("lost", "#L1", "#L2", 10, 0, 10, 400));
    two(link("s1", "#S1", "#S2", -10, -30, 0, -500), link("s2", "#S2", "#S3", 0, -500, 10, 0));
    Run run = run(ONE);
    assertThat(run.gaps())
        .containsExactly("TOO_FAR_APART 1 | one one/a.gml t:T n2 | two two/a.gml t:T s2 = 8.00");
    assertThat(run(ONE.with(8, 50)).value()).isEqualTo("1");
  }

  /** AC-12 and AC-16: also between pairs at the same distance. */
  @Test
  void theOrderOfTheFoldersChangesOnlyTheOrderOfTheSides() {
    String[] north = {
      link("n1", "#N1", "#N2", -10, 10, 0, 500), link("n2", "#N2", "#N3", 0, 500, 10, 10)
    };
    String[] south = {
      link("s1", "#S1", "#S2", -10, -10, 0, -500), link("s2", "#S2", "#S3", 0, -500, 10, -10)
    };
    one(north);
    two(south);
    String gap = run(ONE).gaps().getFirst();
    one(south);
    two(north);
    String swapped = run(ONE).gaps().getFirst();
    assertThat(gap).matches("TOO_FAR_APART 1 \\| one .* n(\\d) \\| two .* s\\1 = 20.00");
    assertThat(swapped)
        .isEqualTo(
            gap.replaceAll(
                "one one/a.gml t:T n(.) . two two/a.gml t:T s(.)",
                "one one/a.gml t:T s$2 | two two/a.gml t:T n$1"));
  }

  /** EC-4: several object types, in two files and formats, are one network. */
  @Test
  void allObjectTypesWithTheModelAreOneNetwork() {
    one(link("a", "#1", "#2", 0, 0, 0, 100), link("x", "#8", "#9", 900, 0, 900, 100));
    Path folder = dir.resolve("one");
    Data.geoPackage(
        folder.resolve("b.gpkg"),
        "CREATE TABLE T (fid INTEGER PRIMARY KEY, a REAL, b TEXT, G BLOB)",
        Data.listed("T"),
        "INSERT INTO gpkg_geometry_columns VALUES ('T', 'G', 7)",
        "INSERT INTO T VALUES (1, 2.0, '3', "
            + Data.geometry(7, Data.line(571_000, 5_540_000, 571_000, 5_541_000))
            + "), (2, 3.0, NULL, "
            + Data.geometry(7, Data.line(571_000, 5_541_000, 571_000, 5_542_000))
            + ")");
    Data.description(
        folder,
        Crossings.entry("a.gml", "t:T")
            + ", "
            + Crossings.entry("b.gpkg", "T").replace("t:g", "G").replace("t:", ""));
    two(fromSouth(0));
    Run run = run(ONE);
    assertThat(run.value()).isEqualTo("1");
    assertThat(run.hints()).containsExactly("SEPARATE_PARTS one = 1");
  }

  /** EC-5. */
  @Test
  void aNetworkWithoutLinksHasNoRoadAnywhere() {
    one(fromNorth(0));
    two();
    Run run = run(Given.of(list("1", 0, 0, "2", 0, 5_000)));
    assertThat(run.value()).isEqualTo("0");
    assertThat(run.gaps()).containsExactly("ROAD_MISSING 1 | two", "ROAD_MISSING 2 | two");
    assertThat(run.hints()).isEmpty();
  }

  /** AC-13: no geometry, a gap in the line, outside the area; all still connect others. */
  @Test
  void linksWithoutEndsAreCounted() {
    String nodes = Crossings.node("a", "#N2") + Crossings.node("b", "#N3");
    one(
        link("a", "#N1", "#N2", 0, 0, 0, 100),
        "<t:T gml:id='none'>" + nodes + "</t:T>",
        "<t:T gml:id='twice'>" + Crossings.line(0, 1, 0, 9) + Crossings.line(0, 1, 0, 9) + "</t:T>",
        link("c", "#N3", "#N4", 0, 300, 0, 400),
        "<t:T gml:id='away'>"
            + Crossings.line(0, 0, 0, 1).replace("50.0", "10.0")
            + Crossings.node("a", "#N4")
            + "</t:T>");
    two(fromSouth(0));
    Run run = run(ONE);
    assertThat(run.value()).isEqualTo("1");
    assertThat(run.hints())
        .containsExactly("SEPARATE_PARTS one = 1", "LINE_WITHOUT_ENDS one one/a.gml t:T none = 3");
  }

  /** AC-6. */
  @Test
  void exactlyTwoNetworksAreNeeded() {
    one(fromNorth(0));
    Path other = dir.resolve("two");
    network(other, fromSouth(0));
    Data.description(other, Data.type("a.gml", "t:T", ""));
    Run alone = run(ONE);
    assertThat(alone.status()).isEqualTo(ExecutionStatus.INAPPLICABLE);
    assertThat(alone.value()).isNull();
    assertThat(alone.limitations()).containsExactly("TWO_NETWORKS_NEEDED");
    assertThat(alone.details()).isEqualTo(Map.of("connectedCrossings", "0", "crossings", "0"));
    assertThat(alone.hints()).contains("NETWORKS_FOUND https://example.org/m = 1");

    // a third dataset without links does not matter, one with links does
    network(dir.resolve("three"), fromSouth(0));
    assertThat(run(ONE).value()).isEqualTo("1");
    two(fromSouth(0));
    assertThat(run(ONE).limitations()).containsExactly("TWO_NETWORKS_NEEDED");
  }

  /** AC-14. */
  @Test
  void linksInOtherSystemsCannotBeCompared() {
    one(
        fromNorth(0),
        fromNorth(0).replace("4258", "5514"),
        fromNorth(0).replace("4258", "5514"),
        fromNorth(0).replace("http://www.opengis.net/def/crs/EPSG/0/4258", "local"));
    two(fromSouth(0));
    Run run = run(ONE);
    inconclusive(run, "REFERENCE_SYSTEM_NOT_SUPPORTED");
    assertThat(run.gaps())
        .containsExactly(
            "REFERENCE_SYSTEM_NOT_SUPPORTED one one/a.gml t:T = 2",
            "REFERENCE_SYSTEM_NOT_SUPPORTED one one/a.gml t:T = 1");
    assertThat(run.evidence()).contains("EPSG 5514").doesNotContain("local");
  }

  @Test
  void unusableDataGivesNoValue() {
    one(fromNorth(0));
    two(fromSouth(0).replaceFirst("<gml:posList>", "<gml:posList>x "));
    inconclusive(run(ONE), "DATASET_UNREADABLE");
    Data.write(dir.resolve("two/dataset-description.json"), "{}");
    inconclusive(run(ONE), "DESCRIPTION_INVALID");
  }

  /** AC-5: a model without the roles, with too many, or that is none. */
  @Test
  void theModelMustDescribeLinks() {
    one(fromNorth(0));
    two(fromSouth(0));
    String model = Crossings.MODEL;
    for (String other :
        List.of(
            "{}",
            model.replace("primary-geometry", "secondary-geometry"),
            model.replace(
                "\"p1\": { \"type\": \"string\", \"x-ogc-role\": \"id\" }",
                "\"p1\": { \"format\": \"geometry-point\", \"x-ogc-role\": \"primary-geometry\" }"),
            model.replaceFirst("\"x-ogc-collectionId\": \"n\"", "\"x-ogc-collectionId\": \"k\""),
            model.replace("\"x-ogc-collectionId\": \"other\"", "\"x-ogc-collectionId\": \"n\""),
            model.replace(", \"x-ogc-collectionId\": \"n\"", ""))) {
      Run run = run(ONE.withModel(other));
      inconclusive(run, "MODEL_UNUSABLE");
      assertThat(run.gaps()).containsExactly("MODEL_UNUSABLE https://example.org/m");
    }
  }

  private static JsonObject parameters(Map<String, JsonValue> changes) {
    byte[] empty = new byte[0];
    Map<String, JsonValue> members =
        new java.util.HashMap<>(
            Map.of(
                "crossings",
                new ArtifactRef(Crossings.LIST_ID, Digests.sha256(empty)).toJson(),
                "links",
                new ArtifactRef(Crossings.MODEL_ID, Digests.sha256(empty)).toJson(),
                "toleranceMetres",
                new JsonNumber("5"),
                "searchRadiusMetres",
                new JsonNumber("50.0")));
    members.putAll(changes);
    return new JsonObject(members);
  }

  /** AC-3: a missing list is the first problem. AC-4: the radius is not below the tolerance. */
  @Test
  void parametersAreCheckedFirst() throws Exception {
    Run missing = Crossings.run(dir, parameters(Map.of()), Map.of());
    inconclusive(missing, "CROSSINGS_UNUSABLE");
    assertThat(missing.gaps()).containsExactly("CROSSINGS_UNUSABLE " + Crossings.LIST_ID);

    for (Map<String, JsonValue> changes :
        List.<Map<String, JsonValue>>of(
            Map.of("searchRadiusMetres", new JsonNumber("4")),
            Map.of("searchRadiusMetres", new JsonNumber("1001")),
            Map.of("toleranceMetres", new JsonNumber("0")),
            Map.of("toleranceMetres", new JsonNumber("2.5")),
            Map.of("toleranceMetres", new JsonString("5")),
            Map.of("links", new JsonString("x")),
            Map.of("more", new JsonString("x")))) {
      Run run = Crossings.run(dir, parameters(changes), Map.of());
      assertThat(run.status()).isEqualTo(ExecutionStatus.ERROR);
      assertThat(run.limitations()).containsExactly("PARAMETERS_INVALID");
      assertThat(run.evidence()).isEmpty();
    }
    assertThat(
            Crossings.execute(
                    dir,
                    dir,
                    parameters(Map.of()),
                    Map.of(),
                    new JsonObject(Map.of("x", new JsonString("y"))))
                .limitations())
        .containsExactly("CHECK_CONFIGURATION_INVALID");
  }

  /** AC-11 and AC-12: id and position from the list, no title, and no coordinate of the data. */
  @Test
  void theEvidenceHasOnlyThePositionOfTheList() {
    one(fromNorth(12.3));
    two(fromSouth(12.3));
    Run run =
        run(
            Given.of(
                Crossings.listOf(
                    "{\"type\":\"Feature\",\"id\":\"A-1\",\"properties\":{\"title\":\"TITLE\"},"
                        + "\"geometry\":{\"type\":\"Point\",\"coordinates\":[10,50.00000]}}")));
    assertThat(run.evidence().replaceAll("\\s", ""))
        .contains("\"place\":{\"crossing\":{\"id\":\"A-1\",\"longitude\":10,\"latitude\":50}}")
        .contains("\"place\":{\"folder\":\"one\",\"file\":\"one/a.gml\",\"type\":\"t:T\",")
        .contains("{\"name\":\"distance\",\"value\":24.60,\"unit\":\"m\"}")
        .doesNotContain("TITLE", "50.0", "49.9", "#N1", "N2");
  }

  /** AC-4 and the technical constraints. */
  @Test
  void theDefinitionNamesNoDataModel() throws Exception {
    ConnectedCrossingsCheck check = new ConnectedCrossingsCheck();
    try (var document =
        Objects.requireNonNull(check.openDefinition(check.definitions().iterator().next()))) {
      assertThat(new String(document.readAllBytes(), UTF_8).replace("ROAD_MISSING", ""))
          .doesNotContainPattern("(?i)inspire|road|transport|auria|borea")
          .contains("WGS 84", "WHAT IS MET:", "NOT SAID:", "TWO_NETWORKS_NEEDED");
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"crossing/", "crossing/internal/"})
  void theCodeNamesNoDataModel(String folder) throws Exception {
    Path sources =
        Path.of(System.getProperty("main.sources", "src/main/java"))
            .resolve("org/openfitnessframework/off/checks/interoperability/" + folder);
    try (var files = Files.list(sources)) {
      for (Path file : files.filter(Files::isRegularFile).toList()) {
        assertThat(Files.readString(file).replace("ROAD_MISSING", ""))
            .doesNotContainPattern("(?i)inspire|road|startNode|endNode|auria|borea");
      }
    }
  }
}
