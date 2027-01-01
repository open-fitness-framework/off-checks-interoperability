package org.openfitnessframework.off.checks.interoperability.e2e;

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
import java.util.List;
import java.util.stream.Stream;

/**
 * The published example of parks and trees as a snapshot with two datasets, one in GML and one as a
 * GeoPackage. Descriptions and models are those of {@code artifacts/examples/parks-and-trees}; the
 * data is generated.
 */
public final class ParksAndTrees {

  /** The files of the snapshot, relative to its folder. */
  public static final List<String> FILES =
      List.of(
          "geopackage/dataset-description.json",
          "geopackage/green.gpkg",
          "geopackage/models/park.json",
          "geopackage/models/tree.json",
          "gml/dataset-description.json",
          "gml/models/park.json",
          "gml/models/tree.json",
          "gml/parks-and-trees.gml");

  private static final String GML =
      """
      <?xml version="1.0" encoding="UTF-8"?>
      <pt:Collection xmlns:pt="https://example.org/parks-and-trees"
          xmlns:gml="http://www.opengis.net/gml/3.2" xmlns:xlink="http://www.w3.org/1999/xlink"
          gml:id="c">
        <pt:member>
          <pt:Park gml:id="p1">
            <pt:registerNumber>N-1</pt:registerNumber>
            <pt:name>Mill Park</pt:name>
            <pt:outline>
              <gml:Polygon gml:id="p1g" srsName="http://www.opengis.net/def/crs/EPSG/0/25832">
                <gml:exterior><gml:LinearRing>
                  <gml:posList>500000 5600000 500100 5600000 500100 5600100 500000 5600000</gml:posList>
                </gml:LinearRing></gml:exterior>
              </gml:Polygon>
            </pt:outline>
            <pt:openSince>1987-05-01</pt:openSince>
            <pt:address>
              <pt:Address><pt:street>Mill Lane 1</pt:street><pt:town>Northtown</pt:town></pt:Address>
            </pt:address>
          </pt:Park>
        </pt:member>
      <!-- trees -->
      </pt:Collection>
      """;

  private static final String TREE =
      """
        <pt:member>
          <pt:Tree gml:id="t%1$d">
            <pt:number>
              <pt:TreeNumber><pt:district>West</pt:district><pt:serial>%1$d</pt:serial></pt:TreeNumber>
            </pt:number>
            <pt:trunk>
              <gml:Point gml:id="t%1$dg" srsName="http://www.opengis.net/def/crs/EPSG/0/25832">
                <gml:pos>50001%1$d 5600010</gml:pos>
              </gml:Point>
            </pt:trunk>
            <pt:standsIn xlink:href="#p1"/>
            <pt:species>%2$s</pt:species>
            <pt:height>1%1$d.5</pt:height>
            <pt:sponsor>Garden club</pt:sponsor>
          </pt:Tree>
        </pt:member>
        <pt:member>
          <pt:Inspection gml:id="i%1$d">
            <pt:tree xlink:href="#t%1$d"/>
            <pt:date>2026-09-0%1$d</pt:date>
            <pt:state>%3$s</pt:state>
          </pt:Inspection>
        </pt:member>
      """;

  private ParksAndTrees() {}

  /**
   * Puts the whole snapshot into a folder.
   *
   * @param folder the folder
   * @return the folder
   */
  public static Path create(Path folder) {
    Path example = published();
    try {
      for (String dataset : List.of("gml", "geopackage")) {
        Path models = Files.createDirectories(folder.resolve(dataset).resolve("models"));
        for (String model : List.of("park.json", "tree.json")) {
          Files.copy(example.resolve("models").resolve(model), models.resolve(model));
        }
        String description = dataset + "/dataset-description.json";
        Files.copy(example.resolve(description), folder.resolve(description));
      }
      String trees =
          TREE.formatted(1, "Quercus", "good")
              + TREE.formatted(2, "Tilia", "poor")
              + TREE.formatted(3, "unknown", "fair");
      Files.writeString(
          folder.resolve("gml/parks-and-trees.gml"), GML.replace("<!-- trees -->", trees), UTF_8);
      geoPackage(folder.resolve("geopackage/green.gpkg"));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return folder;
  }

  /**
   * The folder of the published example.
   *
   * @return the folder in this repository
   */
  public static Path published() {
    return Path.of(System.getProperty("artifacts", "artifacts"))
        .resolve("examples/parks-and-trees");
  }

  /**
   * All published JSON files of the example.
   *
   * @return the files
   */
  public static List<Path> publishedFiles() {
    try (Stream<Path> files = Files.walk(published())) {
      return files.filter(Files::isRegularFile).sorted().toList();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static void geoPackage(Path file) {
    try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + file);
        Statement statement = connection.createStatement()) {
      connection.setAutoCommit(false);
      statement.execute("PRAGMA application_id = 0x47504B47");
      statement.execute("PRAGMA user_version = 10300");
      for (String sql :
          List.of(
              "CREATE TABLE gpkg_spatial_ref_sys (srs_name TEXT NOT NULL, srs_id INTEGER PRIMARY"
                  + " KEY, organization TEXT NOT NULL, organization_coordsys_id INTEGER NOT NULL,"
                  + " definition TEXT NOT NULL, description TEXT)",
              "INSERT INTO gpkg_spatial_ref_sys VALUES ('ETRS89 / UTM zone 32N', 25832, 'EPSG',"
                  + " 25832, 'undefined', NULL)",
              "CREATE TABLE gpkg_contents (table_name TEXT NOT NULL PRIMARY KEY, data_type TEXT NOT"
                  + " NULL, identifier TEXT UNIQUE, description TEXT DEFAULT '', last_change"
                  + " DATETIME NOT NULL, min_x DOUBLE, min_y DOUBLE, max_x DOUBLE, max_y DOUBLE,"
                  + " srs_id INTEGER)",
              "INSERT INTO gpkg_contents (table_name, data_type, identifier, last_change, srs_id)"
                  + " VALUES ('green_space', 'features', 'a', '2027-01-01T00:00:00Z', 25832),"
                  + " ('tree_register', 'features', 'b', '2027-01-01T00:00:00Z', 25832),"
                  + " ('tree_visit', 'attributes', 'c', '2027-01-01T00:00:00Z', NULL)",
              "CREATE TABLE gpkg_geometry_columns (table_name TEXT NOT NULL, column_name TEXT NOT"
                  + " NULL, geometry_type_name TEXT NOT NULL, srs_id INTEGER NOT NULL, z TINYINT"
                  + " NOT NULL, m TINYINT NOT NULL)",
              "INSERT INTO gpkg_geometry_columns VALUES ('green_space', 'geom', 'POLYGON', 25832,"
                  + " 0, 0), ('tree_register', 'geom', 'POINT', 25832, 0, 0)",
              "CREATE TABLE green_space (fid INTEGER PRIMARY KEY, geom BLOB, GS_NO TEXT, GS_NAME"
                  + " TEXT, OPEN_DATE DATE, STREET TEXT, TOWN TEXT)",
              "CREATE TABLE tree_register (fid INTEGER PRIMARY KEY, geom BLOB, DISTRICT TEXT,"
                  + " TREE_NO TEXT, GS_ID INTEGER, SP TEXT, HEIGHT_M DOUBLE, SPONSOR TEXT)",
              "CREATE TABLE tree_visit (fid INTEGER PRIMARY KEY, TREE_ID INTEGER, VISIT_DATE DATE,"
                  + " COND TEXT)",
              "INSERT INTO tree_visit VALUES (1, 1, '2026-09-01', 'A'), (2, 2, '2026-09-02', 'C'),"
                  + " (3, 3, '2026-09-03', 'B')")) {
        statement.execute(sql);
      }
      try (PreparedStatement insert =
          connection.prepareStatement(
              "INSERT INTO green_space VALUES (1, ?, 'S-1', 'Castle Park', '1990-06-01', 'Castle"
                  + " Road 2', 'Southtown')")) {
        insert.setBytes(
            1,
            geometry(
                3, 1, 4, 500000.0, 5600000.0, 500100.0, 5600000.0, 500100.0, 5600100.0, 500000.0,
                5600000.0));
        insert.executeUpdate();
      }
      try (PreparedStatement insert =
          connection.prepareStatement(
              "INSERT INTO tree_register VALUES (?, ?, 'East', ?, 1, ?, 12.5, 'Garden club')")) {
        int row = 1;
        for (String species : List.of("10", "30", "99")) {
          insert.setInt(1, row);
          insert.setBytes(2, geometry(1, 500010.0 + row, 5600010.0));
          insert.setString(3, "T" + row++);
          insert.setString(4, species);
          insert.executeUpdate();
        }
      }
      connection.commit();
    } catch (SQLException e) {
      throw new IllegalStateException("the GeoPackage of the example could not be written", e);
    }
  }

  /** A geometry with the header of GeoPackage: integers are counts, doubles are coordinates. */
  private static byte[] geometry(int type, Number... content) {
    ByteBuffer bytes = ByteBuffer.allocate(200).order(ByteOrder.LITTLE_ENDIAN);
    bytes.put((byte) 'G').put((byte) 'P').put((byte) 0).put((byte) 1).putInt(25832);
    bytes.put((byte) 1).putInt(type);
    for (Number number : content) {
      if (number instanceof Integer count) {
        bytes.putInt(count);
      } else {
        bytes.putDouble(number.doubleValue());
      }
    }
    byte[] result = new byte[bytes.position()];
    bytes.flip().get(result);
    return result;
  }
}
