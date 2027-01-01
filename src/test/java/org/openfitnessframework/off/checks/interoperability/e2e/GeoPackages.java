package org.openfitnessframework.off.checks.interoperability.e2e;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;

/** Generates the GeoPackages of the tests. None is committed. */
public final class GeoPackages {

  /** Stands in every cell of {@link #marked(Path, int)}: a value that must not get out. */
  public static final String MARKER = "zz-marker-7f3a";

  /** The marker of the cells that hold a number. */
  public static final String MARKER_NUMBER = "7319.0427";

  private GeoPackages() {}

  /**
   * A GeoPackage with a marker in every cell but the row numbers.
   *
   * @param file the file to create
   * @param rows the number of rows
   * @return the file
   */
  public static Path marked(Path file, int rows) {
    return write(
        file, rows, MARKER, Double.valueOf(MARKER_NUMBER), ("GP" + MARKER).getBytes(UTF_8));
  }

  /**
   * A GeoPackage with a number in every cell.
   *
   * @param file the file to create
   * @param rows the number of rows
   * @return the file
   */
  public static Path numbers(Path file, int rows) {
    return write(file, rows, 1, 2.5, 3);
  }

  private static Path write(Path file, int rows, Object... cells) {
    try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + file);
        Statement statement = connection.createStatement()) {
      connection.setAutoCommit(false);
      statement.execute("PRAGMA application_id = 0x47504B47");
      statement.execute("PRAGMA user_version = 10300");
      statement.execute(
          "CREATE TABLE gpkg_contents (table_name TEXT NOT NULL PRIMARY KEY, data_type TEXT NOT"
              + " NULL, identifier TEXT UNIQUE, description TEXT DEFAULT '', last_change DATETIME"
              + " NOT NULL, min_x DOUBLE, min_y DOUBLE, max_x DOUBLE, max_y DOUBLE, srs_id"
              + " INTEGER)");
      // no column has a type, so that SQLite keeps every cell as it is given
      statement.execute("CREATE TABLE things (label, height, shape)");
      try (PreparedStatement contents =
          connection.prepareStatement(
              "INSERT INTO gpkg_contents (table_name, data_type, identifier, description,"
                  + " last_change) VALUES ('things', 'attributes', ?, ?, '2027-01-01T00:00:00Z')")) {
        contents.setString(1, MARKER);
        contents.setString(2, MARKER);
        contents.executeUpdate();
      }
      try (PreparedStatement insert =
          connection.prepareStatement("INSERT INTO things VALUES (?, ?, ?)")) {
        for (int row = 0; row < rows; row++) {
          for (int i = 0; i < cells.length; i++) {
            insert.setObject(i + 1, cells[i]);
          }
          insert.addBatch();
        }
        insert.executeBatch();
      }
      connection.commit();
      return file;
    } catch (SQLException e) {
      throw new IllegalStateException("the GeoPackage of the test could not be written", e);
    }
  }
}
