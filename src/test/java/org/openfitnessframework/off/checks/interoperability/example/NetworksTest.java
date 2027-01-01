package org.openfitnessframework.off.checks.interoperability.example;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.openfitnessframework.off.checks.interoperability.example.Published.Section;
import org.openfitnessframework.off.core.json.JsonArray;
import org.openfitnessframework.off.core.json.JsonNumber;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.JsonValue;
import org.openfitnessframework.off.core.json.OffJson;

/** The published networks, read from their data files (PROJ-9 AC-2 to AC-4, AC-8, AC-9). */
class NetworksTest {

  private static final double CENTIMETRE = 0.01;
  private static final Map<String, String> BOREA_CLASSES =
      Map.of(
          "1",
          "mainRoad",
          "2",
          "firstClass",
          "3",
          "secondClass",
          "4",
          "thirdClass",
          "99",
          "secondClass");

  private static Map<String, Published> all = Map.of();

  @BeforeAll
  static void read() throws Exception {
    all =
        Map.of(
            "auria/1", Published.gml(file("auria/1/auria-roads.gml")),
            "auria/2", Published.gml(file("auria/2/auria-roads.gml")),
            "borea", Published.geoPackage(file("borea/1/borea-roads.gpkg")));
  }

  private static Path file(String path) {
    return RoadExamples.ROADS.resolve(path);
  }

  private static Published network(String name) {
    return Objects.requireNonNull(all.get(name));
  }

  /** AC-2: each segment goes as far to the west as its source goes to the east. */
  @Test
  void theShapesAreThoseOfTheSourcesMirroredAndNotScaled() throws Exception {
    for (Map.Entry<String, Published> entry : all.entrySet()) {
      String source = entry.getKey().startsWith("auria") ? "auria.geojson" : "borea.geojson";
      List<List<Point>> shapes = new ArrayList<>();
      Set<Integer> atCrossings = new HashSet<>();
      for (JsonValue feature : array(json(file("sources/" + source)), "features")) {
        if (((JsonObject) member(feature, "properties")).members().containsKey("crossing")) {
          atCrossings.add(shapes.size());
        }
        shapes.add(
            array(member(feature, "geometry"), "coordinates").stream()
                .map(p -> new Point(number(p, 0), number(p, 1)))
                .toList());
      }
      List<Section> links = entry.getValue().links();
      assertThat(links).hasSameSizeAs(shapes);
      assertThat(atCrossings).hasSize(10);
      for (int i = 0; i < links.size(); i++) {
        List<Point> line = links.get(i).line();
        List<Point> shape = shapes.get(i);
        double left = length(shape);
        for (int k = 1; k < shape.size(); k++) {
          Point expected = Published.vector(shape.get(k - 1), shape.get(k));
          left -= Published.metres(shape.get(k - 1), shape.get(k));
          // EC-2: the last 500 m may be bent to the crossing
          if (atCrossings.contains(i) && left < 500) {
            break;
          }
          Point found = Published.vector(line.get(k - 1), line.get(k));
          double tolerance = 0.03 + 0.003 * expected.distance(new Point(0, 0));
          assertThat(found.x()).isCloseTo(-expected.x(), within(tolerance));
          assertThat(found.y()).isCloseTo(expected.y(), within(tolerance));
        }
        assertThat(length(line))
            .isCloseTo(
                length(shape), within(atCrossings.contains(i) ? 30 : 0.1 + length(shape) / 2000));
      }
    }
  }

  @Test
  void theCountriesLieInTheSeaOnTheirSideOfTheBorder() {
    all.forEach((name, network) -> {
      for (Section link : network.links()) {
        List<Point> line = link.line();
        for (int i = 0; i < line.size(); i++) {
          Point place = line.get(i);
          assertThat(place.x()).isBetween(6.0, 7.9);
          assertThat(place.y()).isBetween(55.0, 56.0);
          boolean atBorder =
              Border.CROSSINGS.stream().anyMatch(c -> Published.metres(c, place) < 15.2);
          if (!atBorder) {
            assertThat(northOfTheBorder(place)).as(name).isEqualTo(name.startsWith("auria"));
          }
          if (i > 0 && !atBorder) {
            assertThat(crossesTheBorder(line.get(i - 1), place)).as(name).isFalse();
          }
        }
      }
    });
    assertThat(Border.LINE).containsAll(Border.CROSSINGS);
  }

  @Test
  void everyNetworkIsConnectedAndItsNodesLieAtTheEnds() {
    for (Published network : all.values()) {
      assertThat(network.links()).hasSizeBetween(300, 380);
      assertThat(network.links()).extracting(Section::id).doesNotHaveDuplicates();
      assertThat(network.links()).allSatisfy(l -> assertThat(l.roadClass()).isNotEmpty());
      Map<String, List<Section>> byNode = new HashMap<>();
      for (Section link : network.links()) {
        assertThat(link.line().getFirst()).isEqualTo(network.nodes().get(link.from()));
        assertThat(link.line().getLast()).isEqualTo(network.nodes().get(link.to()));
        byNode.computeIfAbsent(link.from(), n -> new ArrayList<>()).add(link);
        byNode.computeIfAbsent(link.to(), n -> new ArrayList<>()).add(link);
      }
      assertThat(byNode.keySet()).isEqualTo(network.nodes().keySet());
      Set<String> reached = new HashSet<>();
      Deque<String> next = new ArrayDeque<>(List.of(network.links().getFirst().from()));
      while (!next.isEmpty()) {
        String node = next.remove();
        if (reached.add(node)) {
          for (Section link : Objects.requireNonNull(byNode.get(node))) {
            next.add(link.from());
            next.add(link.to());
          }
        }
      }
      assertThat(reached).isEqualTo(network.nodes().keySet());
    }
  }

  @Test
  void oneRoadOfEachCountryEndsAtEachCrossingWithTheSameClass() {
    assertThat(Border.CROSSINGS).hasSize(10);
    for (int number = 1; number <= 10; number++) {
      Point crossing = Border.crossing(number);
      Map<Section, Double> north = network("auria/2").endsNear(crossing, 100);
      Map<Section, Double> south = network("borea").endsNear(crossing, 100);
      assertThat(north).as("crossing %s", number).hasSize(1);
      assertThat(south).as("crossing %s", number).hasSize(1);
      assertThat(north.values()).allSatisfy(d -> assertThat(d).isLessThanOrEqualTo(CENTIMETRE));
      assertThat(south.values()).allSatisfy(d -> assertThat(d).isLessThanOrEqualTo(CENTIMETRE));
      String national = south.keySet().iterator().next().roadClass();
      assertThat(north.keySet().iterator().next().roadClass())
          .as("crossing %s", number)
          .isEqualTo(BOREA_CLASSES.get(national));
      assertThat(national.equals("99")).isEqualTo(number == Countries.UNEXPLAINED);

      Map<Section, Double> first = network("auria/1").endsNear(crossing, 100);
      assertThat(first).as("crossing %s", number).hasSize(1);
      assertThat(first.values().iterator().next())
          .isCloseTo(
              number == Countries.GAP ? 15.0 : 0,
              within(number == Countries.GAP ? 0.1 : CENTIMETRE));
    }
  }

  @Test
  void theVersionsOfAuriaDifferInTheLastPointOfOneLinkAndItsNode() throws Exception {
    List<String> one = Files.readAllLines(file("auria/1/auria-roads.gml"));
    List<String> two = Files.readAllLines(file("auria/2/auria-roads.gml"));
    assertThat(one).hasSameSizeAs(two);
    List<Integer> different = new ArrayList<>();
    for (int i = 0; i < one.size(); i++) {
      if (!one.get(i).equals(two.get(i))) {
        different.add(i);
      }
    }
    assertThat(different).hasSize(2);

    List<Section> before = network("auria/1").links();
    List<Section> after = network("auria/2").links();
    for (int i = 0; i < before.size(); i++) {
      List<Point> line = before.get(i).line();
      if (!before.get(i).equals(after.get(i))) {
        assertThat(line.subList(0, line.size() - 1))
            .isEqualTo(after.get(i).line().subList(0, line.size() - 1));
        assertThat(network("auria/1").nodes().get(before.get(i).to())).isEqualTo(line.getLast());
      }
    }
  }

  @Test
  void versionTwoOfBoreaExplainsOnlyWhatVersionOneDoesNot() throws Exception {
    assertThat(file("borea/2/borea-roads.gpkg"))
        .hasBinaryContent(Files.readAllBytes(file("borea/1/borea-roads.gpkg")));
    assertThat(network("borea").links().stream().filter(l -> l.roadClass().equals("99")))
        .hasSize(24);
    String one = Files.readString(file("borea/1/dataset-description.json"));
    String two = Files.readString(file("borea/2/dataset-description.json"));
    assertThat(one).doesNotContain("99");
    assertThat(two.replaceAll(",\\s*\"99\": \"secondClass\"", "")).isEqualTo(one);
    assertThat(two).isNotEqualTo(one);
  }

  /** The expected value comes from other formulas (Snyder 1987, equations 8-9 to 8-13). */
  @Test
  void theProjectionIsThatOfUtmZone32() {
    Point place = Plane.UTM_32.point(6.9, 55.5);
    assertThat(place.x()).isCloseTo(367_352.357, within(0.002));
    assertThat(place.y()).isCloseTo(6_152_436.952, within(0.002));
    Point back = Plane.UTM_32.degrees(place);
    assertThat(back.distance(new Point(6.9, 55.5))).isLessThan(1e-9);
  }

  /** Counts how often the border is south of a place. */
  private static boolean northOfTheBorder(Point place) {
    boolean north = false;
    for (int i = 1; i < Border.LINE.size(); i++) {
      Point a = Border.LINE.get(i - 1);
      Point b = Border.LINE.get(i);
      if (a.x() > place.x() != b.x() > place.x()) {
        double latitude = a.towards(b, (place.x() - a.x()) / (b.x() - a.x())).y();
        if (latitude < place.y()) {
          north = !north;
        }
      }
    }
    return north;
  }

  private static boolean crossesTheBorder(Point from, Point to) {
    for (int i = 1; i < Border.LINE.size(); i++) {
      Point a = Border.LINE.get(i - 1);
      Point b = Border.LINE.get(i);
      if (side(from, to, a) * side(from, to, b) < 0 && side(a, b, from) * side(a, b, to) < 0) {
        return true;
      }
    }
    return false;
  }

  private static double side(Point from, Point to, Point place) {
    return (to.x() - from.x()) * (place.y() - from.y())
        - (to.y() - from.y()) * (place.x() - from.x());
  }

  private static double length(List<Point> line) {
    double length = 0;
    for (int i = 1; i < line.size(); i++) {
      length += Published.metres(line.get(i - 1), line.get(i));
    }
    return length;
  }

  private static JsonValue json(Path file) throws Exception {
    return OffJson.parse(Files.readAllBytes(file)).value();
  }

  private static JsonValue member(JsonValue object, String name) {
    return Objects.requireNonNull(((JsonObject) object).members().get(name), name);
  }

  private static List<JsonValue> array(JsonValue object, String name) {
    return ((JsonArray) member(object, name)).elements();
  }

  private static double number(JsonValue position, int index) {
    return ((JsonNumber) ((JsonArray) position).elements().get(index))
        .bigDecimalValue()
        .doubleValue();
  }
}
