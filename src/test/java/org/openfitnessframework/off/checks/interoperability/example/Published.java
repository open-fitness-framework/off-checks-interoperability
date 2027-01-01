package org.openfitnessframework.off.checks.interoperability.example;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * A published network as anyone would read it from its data file, in degrees.
 *
 * @param links the links, in the order of the file
 * @param nodes the places of the nodes by their name in the file
 */
record Published(List<Section> links, Map<String, Point> nodes) {

  private static final String GML = "http://www.opengis.net/gml/3.2";
  private static final String NET = "http://inspire.ec.europa.eu/schemas/net/4.0";
  private static final String TN_RO = "http://inspire.ec.europa.eu/schemas/tn-ro/4.0";
  private static final String XLINK = "http://www.w3.org/1999/xlink";

  /**
   * A road link of the file.
   *
   * @param id its name in the file
   * @param from the name of its start node
   * @param to the name of its end node
   * @param roadClass its class as in the file
   * @param line its shape
   */
  record Section(String id, String from, String to, String roadClass, List<Point> line) {}

  static Document document(Path gml) throws Exception {
    DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
    factory.setNamespaceAware(true);
    return factory.newDocumentBuilder().parse(gml.toFile());
  }

  static Published gml(Path file) throws Exception {
    Document document = document(file);
    Map<String, String> classes = new HashMap<>();
    for (Element object : elements(document.getDocumentElement(), TN_RO, "FunctionalRoadClass")) {
      String value = only(object, TN_RO, "functionalClass").getTextContent();
      for (Element reference : elements(object, NET, "element")) {
        classes.put(href(reference), value);
      }
    }
    List<Section> links = new ArrayList<>();
    for (Element link : elements(document.getDocumentElement(), TN_RO, "RoadLink")) {
      String id = link.getAttributeNS(GML, "id");
      links.add(
          new Section(
              id,
              href(only(link, NET, "startNode")),
              href(only(link, NET, "endNode")),
              classes.getOrDefault(id, ""),
              places(only(link, GML, "posList").getTextContent())));
    }
    Map<String, Point> nodes = new LinkedHashMap<>();
    for (Element node : elements(document.getDocumentElement(), TN_RO, "RoadNode")) {
      nodes.put(
          node.getAttributeNS(GML, "id"),
          places(only(node, GML, "pos").getTextContent()).getFirst());
    }
    return new Published(links, nodes);
  }

  static Published geoPackage(Path file) throws Exception {
    List<Section> links = new ArrayList<>();
    Map<String, Point> nodes = new LinkedHashMap<>();
    try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + file);
        Statement statement = connection.createStatement()) {
      try (ResultSet rows =
          statement.executeQuery(
              "SELECT ABS_NR, KN_VON, KN_NACH, STR_KL, GEOM FROM STR_ABS ORDER BY FID")) {
        while (rows.next()) {
          links.add(
              new Section(
                  rows.getString(1),
                  rows.getString(2),
                  rows.getString(3),
                  rows.getString(4),
                  geometry(rows.getBytes(5))));
        }
      }
      try (ResultSet rows =
          statement.executeQuery("SELECT KN_NR, GEOM FROM STR_KNO ORDER BY FID")) {
        while (rows.next()) {
          nodes.put(rows.getString(1), geometry(rows.getBytes(2)).getFirst());
        }
      }
    }
    return new Published(links, nodes);
  }

  /** The links that end within some metres of a place, each with the distance of its end. */
  Map<Section, Double> endsNear(Point place, double metres) {
    Map<Section, Double> near = new LinkedHashMap<>();
    for (Section link : links) {
      for (Point end : List.of(link.line().getFirst(), link.line().getLast())) {
        double distance = metres(place, end);
        if (distance <= metres) {
          near.put(link, distance);
        }
      }
    }
    return near;
  }

  /** The vector from one place to another in metres, to the east and north, for short distances. */
  static Point vector(Point from, Point to) {
    double sine = StrictMath.sin(StrictMath.toRadians((from.y() + to.y()) / 2));
    double e2 = 0.0066943800229;
    double w = StrictMath.sqrt(1 - e2 * sine * sine);
    double east = 6_378_137 / w * StrictMath.sqrt(1 - sine * sine);
    double north = 6_378_137 * (1 - e2) / (w * w * w);
    return new Point(
        StrictMath.toRadians(to.x() - from.x()) * east,
        StrictMath.toRadians(to.y() - from.y()) * north);
  }

  static double metres(Point from, Point to) {
    return vector(from, to).distance(new Point(0, 0));
  }

  static List<Element> elements(Element parent, String namespace, String name) {
    NodeList found = parent.getElementsByTagNameNS(namespace, name);
    List<Element> elements = new ArrayList<>();
    for (int i = 0; i < found.getLength(); i++) {
      elements.add((Element) found.item(i));
    }
    return elements;
  }

  private static Element only(Element parent, String namespace, String name) {
    List<Element> found = elements(parent, namespace, name);
    if (found.size() != 1) {
      throw new AssertionError(found.size() + " elements " + name);
    }
    return found.getFirst();
  }

  private static String href(Element reference) {
    return reference.getAttributeNS(XLINK, "href").substring(1);
  }

  private static List<Point> places(String positions) {
    String[] numbers = positions.strip().split("\\s+", -1);
    List<Point> places = new ArrayList<>();
    for (int i = 0; i < numbers.length; i += 2) {
      places.add(new Point(Double.parseDouble(numbers[i + 1]), Double.parseDouble(numbers[i])));
    }
    return places;
  }

  private static List<Point> geometry(byte[] blob) {
    ByteBuffer bytes = ByteBuffer.wrap(blob).order(ByteOrder.LITTLE_ENDIAN);
    boolean envelope = (bytes.get(3) & 0x0e) != 0;
    bytes.position(8 + (envelope ? 32 : 0) + 1);
    int count = bytes.getInt() == 1 ? 1 : bytes.getInt();
    List<Point> places = new ArrayList<>();
    for (int i = 0; i < count; i++) {
      places.add(Plane.UTM_32.degrees(new Point(bytes.getDouble(), bytes.getDouble())));
    }
    return places;
  }
}
