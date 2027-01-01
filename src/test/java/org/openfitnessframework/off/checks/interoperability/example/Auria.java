package org.openfitnessframework.off.checks.interoperability.example;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Auria's road network in INSPIRE GML 4.0, in degrees of ETRS89 (PROJ-9 AC-6). Identifiers are
 * numbers in the order of the network, so both versions have the same.
 */
final class Auria {

  /** The name of the data file. */
  static final String FILE = "auria-roads.gml";

  /** The road classes of the core model for the ranks 1 to 4. */
  static final List<String> CLASSES =
      List.of("mainRoad", "firstClass", "secondClass", "thirdClass");

  /** The crossings that an E-road uses, with its invented number. */
  private static final Map<Integer, String> E_ROADS = new TreeMap<>(Map.of(5, "E997", 8, "E998"));

  private static final String NAMESPACE = "https://data.auria.example/roads";
  private static final String CODES = "http://inspire.ec.europa.eu/codelist/";
  private static final int DUAL_CARRIAGEWAYS = 2;

  private static final String HEAD =
      """
      <?xml version="1.0" encoding="UTF-8"?>
      <!-- Auria is an invented country. Shapes of the roads: (c) CUZK, CC BY 4.0, mirrored and moved; see NOTICE. -->
      <wfs:FeatureCollection timeStamp="2027-01-01T00:00:00Z" numberMatched="COUNT" numberReturned="COUNT"
          xmlns:wfs="http://www.opengis.net/wfs/2.0"
          xmlns:gml="http://www.opengis.net/gml/3.2"
          xmlns:xlink="http://www.w3.org/1999/xlink"
          xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
          xmlns:base="http://inspire.ec.europa.eu/schemas/base/3.3"
          xmlns:net="http://inspire.ec.europa.eu/schemas/net/4.0"
          xmlns:tn="http://inspire.ec.europa.eu/schemas/tn/4.0"
          xmlns:tn-ro="http://inspire.ec.europa.eu/schemas/tn-ro/4.0"
          xsi:schemaLocation="http://www.opengis.net/wfs/2.0 http://schemas.opengis.net/wfs/2.0/wfs.xsd
            http://inspire.ec.europa.eu/schemas/tn-ro/4.0 http://inspire.ec.europa.eu/schemas/tn-ro/4.0/RoadTransportNetwork.xsd">
      """;
  private static final String LIFESPAN =
      "<net:beginLifespanVersion>2026-10-01T00:00:00Z</net:beginLifespanVersion>";
  private static final String IDENTIFIER =
      """
      <net:inspireId>
        <base:Identifier>
          <base:localId>%s</base:localId>
          <base:namespace>%s</base:namespace>
        </base:Identifier>
      </net:inspireId>
      <net:inNetwork xsi:nil="true" nilReason="unknown"/>\
      """;
  private static final String VALID_FROM = "<tn:validFrom xsi:nil=\"true\" nilReason=\"unknown\"/>";
  private static final String CRS =
      "srsName=\"http://www.opengis.net/def/crs/EPSG/0/4258\" srsDimension=\"2\"";

  private final List<Link> links;
  private final Nodes nodes;
  private final List<String> members = new ArrayList<>();

  private Auria(List<Link> links) {
    this.links = links;
    this.nodes = Nodes.of(links);
  }

  /**
   * Writes a version of the network.
   *
   * @param links its links
   * @return the file
   */
  static byte[] gml(List<Link> links) {
    return new Auria(links).write().getBytes(UTF_8);
  }

  private String write() {
    for (int i = 0; i < links.size(); i++) {
      link(i);
    }
    for (int i = 0; i < nodes.places().size(); i++) {
      node(i);
    }
    List<Road> roads = Road.of(links);
    property(
        "FunctionalRoadClass",
        "functionalClass",
        "FunctionalRoadClassValue/",
        grouped(l -> CLASSES.get(l.rank() - 1)));
    List<Link> dual =
        roads.stream()
            .filter(r -> r.rank() == 2)
            .limit(DUAL_CARRIAGEWAYS)
            .flatMap(r -> r.links().stream())
            .toList();
    property(
        "FormOfWay",
        "formOfWay",
        "FormOfWayValue/",
        grouped(l ->
            l.rank() == 1
                ? "motorway"
                : dual.contains(l) ? "dualCarriageway" : "singleCarriageway"));
    List<String> numbers = numbers(roads, List.of("A", "N", "R", "L"));
    for (int i = 0; i < roads.size(); i++) {
      road(
          "Road",
          String.format(Locale.ROOT, "AU.R.%03d", i + 1),
          roads.get(i),
          "nationalRoadCode",
          numbers.get(i));
    }
    E_ROADS.forEach((crossing, number) ->
        road(
            "ERoad",
            "AU." + number,
            roads.stream().filter(r -> r.reaches(crossing)).findFirst().orElseThrow(),
            "europeanRouteNumber",
            number));
    return HEAD.replace("COUNT", Integer.toString(members.size()))
        + String.join("", members)
        + "</wfs:FeatureCollection>\n";
  }

  /**
   * Invented road numbers: a letter for the class and a number with more digits, the less important
   * the road is.
   *
   * @param roads the roads, sorted by class
   * @param letters one for each class
   * @return a number for each road
   */
  static List<String> numbers(List<Road> roads, List<String> letters) {
    int[] next = {1, 11, 101, 1001};
    return roads.stream().map(r -> letters.get(r.rank() - 1) + next[r.rank() - 1]++).toList();
  }

  private void link(int i) {
    Link link = links.get(i);
    String id = linkId(i);
    String positions = link.line().stream().map(Auria::position).collect(Collectors.joining(" "));
    member(
        "RoadLink",
        id,
        LIFESPAN,
        IDENTIFIER.formatted(id, NAMESPACE),
        "<net:centrelineGeometry>",
        "  <gml:LineString gml:id=\"" + id + ".line\" " + CRS + ">",
        "    <gml:posList>" + positions + "</gml:posList>",
        "  </gml:LineString>",
        "</net:centrelineGeometry>",
        "<net:fictitious>false</net:fictitious>",
        "<net:endNode xlink:href=\"#" + nodeId(nodes.number(link.end())) + "\"/>",
        "<net:startNode xlink:href=\"#" + nodeId(nodes.number(link.start())) + "\"/>",
        VALID_FROM);
  }

  private void node(int i) {
    String id = nodeId(i + 1);
    Point place = nodes.places().get(i);
    String form =
        switch (nodes.degree(place)) {
          case 1 -> "roadEnd";
          case 2 -> "pseudoNode";
          default -> "junction";
        };
    member(
        "RoadNode",
        id,
        LIFESPAN,
        IDENTIFIER.formatted(id, NAMESPACE),
        "<net:geometry>",
        "  <gml:Point gml:id=\"" + id + ".point\" " + CRS + ">",
        "    <gml:pos>" + position(place) + "</gml:pos>",
        "  </gml:Point>",
        "</net:geometry>",
        VALID_FROM,
        "<tn-ro:formOfRoadNode xlink:href=\"" + CODES + "FormOfRoadNodeValue/" + form + "\"/>");
  }

  /** What a value of a property is for a link. */
  private interface Value {
    String of(Link link);
  }

  private Map<String, List<Link>> grouped(Value value) {
    return links.stream()
        .collect(Collectors.groupingBy(value::of, LinkedHashMap::new, Collectors.toList()));
  }

  /** One object for each value, which refers to all links that have it. */
  private void property(
      String type, String element, String list, Map<String, List<Link>> linksByValue) {
    new TreeMap<>(linksByValue)
        .forEach((value, having) -> {
          List<String> lines = new ArrayList<>();
          for (Link link : having) {
            lines.add("<net:networkRef>");
            lines.add("  <net:NetworkReference>");
            lines.add("    <net:element xlink:href=\"#" + linkId(links.indexOf(link)) + "\"/>");
            lines.add("  </net:NetworkReference>");
            lines.add("</net:networkRef>");
          }
          lines.add(LIFESPAN);
          lines.add(VALID_FROM);
          lines.add(
              type.equals("FunctionalRoadClass")
                  ? "<tn-ro:" + element + ">" + value + "</tn-ro:" + element + ">"
                  : "<tn-ro:" + element + " xlink:href=\"" + CODES + list + value + "\"/>");
          member(type, "AU." + type + "." + value, lines.toArray(String[]::new));
        });
  }

  private void road(String type, String id, Road road, String element, String number) {
    List<String> lines = new ArrayList<>();
    lines.add(LIFESPAN);
    lines.add(IDENTIFIER.formatted(id, NAMESPACE));
    for (Link link : road.links()) {
      lines.add("<net:link xlink:href=\"#" + linkId(links.indexOf(link)) + "\"/>");
    }
    lines.add(VALID_FROM);
    lines.add("<tn-ro:" + element + ">" + number + "</tn-ro:" + element + ">");
    member(type, id, lines.toArray(String[]::new));
  }

  private void member(String type, String id, String... lines) {
    members.add(
        "  <wfs:member>\n    <tn-ro:"
            + type
            + " gml:id=\""
            + id
            + "\">\n"
            + String.join("\n", lines).indent(6)
            + "    </tn-ro:"
            + type
            + ">\n  </wfs:member>\n");
  }

  private static String linkId(int index) {
    return String.format(Locale.ROOT, "AU.L.%04d", index + 1);
  }

  private static String nodeId(int number) {
    return String.format(Locale.ROOT, "AU.N.%04d", number);
  }

  /** Latitude before longitude, as EPSG:4258 says. */
  private static String position(Point place) {
    Point degrees = Extract.SEA.degrees(place);
    return String.format(Locale.ROOT, "%.7f %.7f", degrees.y(), degrees.x());
  }
}
