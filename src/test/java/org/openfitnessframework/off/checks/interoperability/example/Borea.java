package org.openfitnessframework.off.checks.interoperability.example;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Borea's national road model as a GeoPackage, in metres of ETRS89 / UTM zone 32 (PROJ-9 AC-7), and
 * its description. Everything but the shapes is invented; the values come from a random generator
 * with a fixed start.
 */
final class Borea {

  /** The name of the data file. */
  static final String FILE = "borea-roads.gpkg";

  /** How many sections have the class {@code 99}. */
  static final int FORMER_MAIN_ROADS = 24;

  private static final int WKB_POINT = 1;
  private static final int WKB_LINE = 2;
  private static final int SRS = 25832;
  private static final String LAST_CHANGE = "2026-11-02T00:00:00.000Z";

  private static final String UTM_32_WKT =
      "PROJCS[\"ETRS89 / UTM zone 32N\",GEOGCS[\"ETRS89\",DATUM[\"European_Terrestrial_Reference_System_1989\","
          + "SPHEROID[\"GRS 1980\",6378137,298.257222101,AUTHORITY[\"EPSG\",\"7019\"]],"
          + "AUTHORITY[\"EPSG\",\"6258\"]],PRIMEM[\"Greenwich\",0,AUTHORITY[\"EPSG\",\"8901\"]],"
          + "UNIT[\"degree\",0.0174532925199433,AUTHORITY[\"EPSG\",\"9122\"]],"
          + "AUTHORITY[\"EPSG\",\"4258\"]],PROJECTION[\"Transverse_Mercator\"],"
          + "PARAMETER[\"latitude_of_origin\",0],PARAMETER[\"central_meridian\",9],"
          + "PARAMETER[\"scale_factor\",0.9996],PARAMETER[\"false_easting\",500000],"
          + "PARAMETER[\"false_northing\",0],UNIT[\"metre\",1,AUTHORITY[\"EPSG\",\"9001\"]],"
          + "AXIS[\"Easting\",EAST],AXIS[\"Northing\",NORTH],AUTHORITY[\"EPSG\",\"25832\"]]";
  private static final String WGS_84_WKT =
      "GEOGCS[\"WGS 84\",DATUM[\"WGS_1984\",SPHEROID[\"WGS 84\",6378137,298.257223563,"
          + "AUTHORITY[\"EPSG\",\"7030\"]],AUTHORITY[\"EPSG\",\"6326\"]],PRIMEM[\"Greenwich\",0,"
          + "AUTHORITY[\"EPSG\",\"8901\"]],UNIT[\"degree\",0.0174532925199433,"
          + "AUTHORITY[\"EPSG\",\"9122\"]],AUTHORITY[\"EPSG\",\"4326\"]]";

  /** The tables that every GeoPackage has (OGC 12-128r15). */
  private static final List<String> TABLES =
      List.of(
          "CREATE TABLE gpkg_spatial_ref_sys (srs_name TEXT NOT NULL, srs_id INTEGER NOT NULL"
              + " PRIMARY KEY, organization TEXT NOT NULL, organization_coordsys_id INTEGER NOT"
              + " NULL, definition TEXT NOT NULL, description TEXT)",
          "INSERT INTO gpkg_spatial_ref_sys VALUES ('Undefined cartesian SRS', -1, 'NONE', -1,"
              + " 'undefined', NULL), ('Undefined geographic SRS', 0, 'NONE', 0, 'undefined',"
              + " NULL), ('WGS 84 geodetic', 4326, 'EPSG', 4326, '"
              + WGS_84_WKT
              + "', NULL), ('ETRS89 / UTM zone 32N', 25832, 'EPSG', 25832, '"
              + UTM_32_WKT
              + "', NULL)",
          "CREATE TABLE gpkg_contents (table_name TEXT NOT NULL PRIMARY KEY, data_type TEXT NOT"
              + " NULL, identifier TEXT UNIQUE, description TEXT DEFAULT '', last_change DATETIME"
              + " NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ','now')), min_x DOUBLE, min_y"
              + " DOUBLE, max_x DOUBLE, max_y DOUBLE, srs_id INTEGER, CONSTRAINT fk_gc_r_srs_id"
              + " FOREIGN KEY (srs_id) REFERENCES gpkg_spatial_ref_sys(srs_id))",
          "CREATE TABLE gpkg_geometry_columns (table_name TEXT NOT NULL, column_name TEXT NOT NULL,"
              + " geometry_type_name TEXT NOT NULL, srs_id INTEGER NOT NULL, z TINYINT NOT NULL, m"
              + " TINYINT NOT NULL, CONSTRAINT pk_geom_cols PRIMARY KEY (table_name, column_name),"
              + " CONSTRAINT uk_gc_table_name UNIQUE (table_name), CONSTRAINT fk_gc_tn FOREIGN KEY"
              + " (table_name) REFERENCES gpkg_contents(table_name), CONSTRAINT fk_gc_srs FOREIGN"
              + " KEY (srs_id) REFERENCES gpkg_spatial_ref_sys (srs_id))",
          "CREATE TABLE STR_ABS (FID INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, GEOM LINESTRING,"
              + " ABS_NR INTEGER, KN_VON INTEGER, KN_NACH INTEGER, STR_KL INTEGER, STR_NR TEXT,"
              + " BREITE DOUBLE, BELAG TEXT, ERH_DAT DATE, MEISTEREI TEXT)",
          "CREATE TABLE STR_KNO (FID INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, GEOM POINT, KN_NR"
              + " INTEGER, HOEHE DOUBLE, ERH_DAT DATE)");

  private static final List<String> DEPOT_BEGINNINGS =
      List.of("Bru", "Dal", "Fen", "Gor", "Hes", "Kol", "Lum", "Tar");
  private static final List<String> DEPOT_ENDS = List.of("avel", "endor", "iskar", "ovane");

  private final List<Link> links;
  private final Nodes nodes;
  private final Set<Link> former;
  private final Random random = new Random(99);

  private Borea(List<Link> links) {
    this.links = links;
    this.nodes = Nodes.of(links);
    this.former = formerMainRoads(links);
  }

  /**
   * Writes the GeoPackage.
   *
   * @param links the network
   * @return the file
   */
  static byte[] geoPackage(List<Link> links) {
    try {
      Path folder = Files.createTempDirectory("borea");
      Path file = folder.resolve(FILE);
      try {
        new Borea(links).write(file);
        return Files.readAllBytes(file);
      } finally {
        Files.deleteIfExists(file);
        Files.delete(folder);
      }
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    } catch (SQLException e) {
      throw new IllegalStateException("the GeoPackage could not be written", e);
    }
  }

  /**
   * The roads that were handed over to the regions: the one at the crossing and those of the same
   * class next to it.
   *
   * @param links the network
   * @return the links with the class {@code 99}
   */
  static Set<Link> formerMainRoads(List<Link> links) {
    Map<Point, List<Link>> ends = Selection.ends(links);
    Link first = Countries.at(links, Countries.UNEXPLAINED);
    Set<Link> former = new HashSet<>();
    former.add(first);
    Deque<Link> next = new ArrayDeque<>(List.of(first));
    while (former.size() < FORMER_MAIN_ROADS) {
      Link link = next.remove();
      for (Point end : List.of(link.start(), link.end())) {
        for (Link neighbour : ends.getOrDefault(end, List.of())) {
          if (neighbour.rank() == first.rank()
              && neighbour.crossing() == 0
              && former.size() < FORMER_MAIN_ROADS
              && former.add(neighbour)) {
            next.add(neighbour);
          }
        }
      }
    }
    return former;
  }

  private void write(Path file) throws SQLException {
    try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + file);
        Statement statement = connection.createStatement()) {
      statement.execute("PRAGMA page_size = 4096");
      statement.execute("PRAGMA application_id = 0x47504B47");
      statement.execute("PRAGMA user_version = 10300");
      connection.setAutoCommit(false);
      for (String sql : TABLES) {
        statement.execute(sql);
      }
      contents(connection, "STR_ABS", "Road sections of Borea", "LINESTRING");
      contents(connection, "STR_KNO", "Road junctions of Borea", "POINT");
      sections(connection);
      junctions(connection);
      connection.commit();
    }
  }

  private void contents(Connection connection, String table, String title, String geometry)
      throws SQLException {
    List<Point> places = links.stream().flatMap(l -> l.line().stream()).map(Borea::metres).toList();
    try (PreparedStatement insert =
        connection.prepareStatement(
            "INSERT INTO gpkg_contents VALUES (?, 'features', ?, ?, ?, ?, ?, ?, ?, 25832)")) {
      insert.setString(1, table);
      insert.setString(2, title);
      insert.setString(
          3, "Invented country. Shapes of the roads: Datenquelle: gip.gv.at, CC BY 4.0, changed");
      insert.setString(4, LAST_CHANGE);
      insert.setDouble(5, places.stream().mapToDouble(Point::x).min().orElseThrow());
      insert.setDouble(6, places.stream().mapToDouble(Point::y).min().orElseThrow());
      insert.setDouble(7, places.stream().mapToDouble(Point::x).max().orElseThrow());
      insert.setDouble(8, places.stream().mapToDouble(Point::y).max().orElseThrow());
      insert.executeUpdate();
    }
    try (PreparedStatement insert =
        connection.prepareStatement(
            "INSERT INTO gpkg_geometry_columns VALUES (?, 'GEOM', ?, 25832, 0, 0)")) {
      insert.setString(1, table);
      insert.setString(2, geometry);
      insert.executeUpdate();
    }
  }

  private void sections(Connection connection) throws SQLException {
    List<Road> roads = Road.of(links);
    List<String> numbers = Auria.numbers(roads, List.of("M", "B", "C", "D"));
    try (PreparedStatement insert =
        connection.prepareStatement(
            "INSERT INTO STR_ABS VALUES (NULL, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
      for (int i = 0; i < links.size(); i++) {
        Link link = links.get(i);
        int road = 0;
        while (!roads.get(road).links().contains(link)) {
          road++;
        }
        insert.setBytes(1, geometry(WKB_LINE, link.line()));
        insert.setInt(2, i + 1);
        insert.setInt(3, nodes.number(link.start()));
        insert.setInt(4, nodes.number(link.end()));
        insert.setInt(5, former.contains(link) ? 99 : link.rank());
        insert.setString(6, numbers.get(road));
        insert.setDouble(7, width(link.rank()));
        insert.setString(8, surface(link.rank()));
        insert.setString(9, survey());
        insert.setString(10, depot(metres(link.line().get(link.line().size() / 2))));
        insert.addBatch();
      }
      insert.executeBatch();
    }
  }

  private void junctions(Connection connection) throws SQLException {
    try (PreparedStatement insert =
        connection.prepareStatement("INSERT INTO STR_KNO VALUES (NULL, ?, ?, ?, ?)")) {
      for (Point place : nodes.places()) {
        insert.setBytes(1, geometry(WKB_POINT, List.of(place)));
        insert.setInt(2, nodes.number(place));
        insert.setDouble(3, height(place));
        insert.setString(4, survey());
        insert.addBatch();
      }
      insert.executeBatch();
    }
  }

  /** The width in steps of 10 cm: 21 m and more for the main roads, 5 m and more for the last. */
  private double width(int rank) {
    int[] least = {210, 85, 65, 50};
    return (least[rank - 1] + random.nextInt(15)) / 10.0;
  }

  /** A note as people write it, not a code. */
  private String surface(int rank) {
    String material = rank == 1 && random.nextInt(3) > 0 ? "concrete" : "asphalt";
    return material + ", renewed in " + (1996 + random.nextInt(30));
  }

  private String survey() {
    return LocalDate.of(2023, 3, 1).plusDays(random.nextInt(1300)).toString();
  }

  /** One of 32 depots, each for a rectangle of the country. */
  private static String depot(Point place) {
    int column = (int) Math.clamp((place.x() - 311_000) / 15_000, 0, 7);
    int row = (int) Math.clamp((place.y() - 6_100_000) / 11_000, 0, 3);
    return DEPOT_BEGINNINGS.get(column) + DEPOT_ENDS.get(row);
  }

  /** Gentle hills, in steps of 10 cm. */
  private static double height(Point place) {
    double hills =
        180
            + 90 * StrictMath.sin(place.x() / 17_000)
            + 60 * StrictMath.cos(place.y() / 11_000 + place.x() / 29_000);
    return Math.round(hills * 10) / 10.0;
  }

  /** A place in UTM zone 32, rounded to millimetres. */
  private static Point metres(Point place) {
    Point degrees = Extract.SEA.degrees(place);
    Point utm = Plane.UTM_32.point(degrees.x(), degrees.y());
    return new Point(Math.round(utm.x() * 1000) / 1000.0, Math.round(utm.y() * 1000) / 1000.0);
  }

  /** A geometry with the header of GeoPackage; lines have their envelope in it. */
  private static byte[] geometry(int type, List<Point> line) {
    List<Point> places = line.stream().map(Borea::metres).toList();
    ByteBuffer bytes = ByteBuffer.allocate(64 + 16 * places.size()).order(ByteOrder.LITTLE_ENDIAN);
    boolean envelope = type == WKB_LINE;
    bytes.put((byte) 'G').put((byte) 'P').put((byte) 0).put((byte) (envelope ? 3 : 1)).putInt(SRS);
    if (envelope) {
      bytes.putDouble(places.stream().mapToDouble(Point::x).min().orElseThrow());
      bytes.putDouble(places.stream().mapToDouble(Point::x).max().orElseThrow());
      bytes.putDouble(places.stream().mapToDouble(Point::y).min().orElseThrow());
      bytes.putDouble(places.stream().mapToDouble(Point::y).max().orElseThrow());
    }
    bytes.put((byte) 1).putInt(type);
    if (type == WKB_LINE) {
      bytes.putInt(places.size());
    }
    for (Point place : places) {
      bytes.putDouble(place.x()).putDouble(place.y());
    }
    byte[] result = new byte[bytes.position()];
    bytes.flip().get(result);
    return result;
  }

  /**
   * The description of the GeoPackage.
   *
   * @param former the class of the core model for {@code 99}, or {@code null} if nobody says what
   *     it means
   * @return the file
   */
  static byte[] description(@Nullable String former) {
    String codes =
        former == null ? "" : String.format(Locale.ROOT, ",\n            \"99\": \"%s\"", former);
    return DESCRIPTION.replace("<99>", codes).getBytes(UTF_8);
  }

  private static final String DESCRIPTION =
      """
      {
        "format": "https://open-fitness-framework.org/formats/dataset-description/0.1",
        "title": "National roads of Borea",
        "language": "en",
        "crs": "http://www.opengis.net/def/crs/EPSG/0/25832",
        "objectTypes": [
          {
            "file": "borea-roads.gpkg",
            "source": "STR_ABS",
            "model": "models/road-link.json",
            "properties": {
              "id": { "from": "ABS_NR", "prefix": "https://data.borea.example/road-section/" },
              "geometry": { "from": "GEOM" },
              "startNode": { "from": "KN_VON" },
              "endNode": { "from": "KN_NACH" },
              "functionalRoadClass": {
                "from": "STR_KL",
                "codes": {
                  "1": "mainRoad",
                  "2": "firstClass",
                  "3": "secondClass",
                  "4": "thirdClass"<99>
                }
              },
              "nationalRoadNumber": { "from": "STR_NR" }
            },
            "additions": {
              "FID": {
                "title": "Technical key",
                "description": "Tells the rows of this table apart. It may change with every delivery.",
                "type": "string"
              },
              "BREITE": {
                "title": "Width of the carriageway",
                "description": "The paved width between the edges of the road, without shoulders.",
                "type": "number",
                "x-ogc-unit": "m"
              },
              "BELAG": {
                "title": "Surface",
                "description": "What the top layer is made of and when it was last renewed, as a note of the depot.",
                "type": "string"
              },
              "ERH_DAT": {
                "title": "Date of the last survey",
                "description": "The day on which the section was last measured on site.",
                "type": "string",
                "format": "date"
              },
              "MEISTEREI": {
                "title": "Maintenance depot",
                "description": "The name of the depot that maintains the section and clears the snow.",
                "type": "string"
              }
            }
          },
          {
            "file": "borea-roads.gpkg",
            "source": "STR_KNO",
            "model": "models/road-node.json",
            "properties": {
              "id": { "from": "KN_NR", "prefix": "https://data.borea.example/road-junction/" },
              "geometry": { "from": "GEOM" }
            },
            "additions": {
              "FID": {
                "title": "Technical key",
                "description": "Tells the rows of this table apart. It may change with every delivery.",
                "type": "string"
              },
              "HOEHE": {
                "title": "Height of the junction",
                "description": "The height of the road surface above sea level.",
                "type": "number",
                "x-ogc-unit": "m"
              },
              "ERH_DAT": {
                "title": "Date of the last survey",
                "description": "The day on which the junction was last measured on site.",
                "type": "string",
                "format": "date"
              }
            }
          }
        ]
      }
      """;
}
