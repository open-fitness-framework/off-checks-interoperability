package org.example.ofe.sample;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import org.example.ofe.sample.evidence.internal.EvidenceLimits;
import org.example.ofe.sample.evidence.internal.EvidenceWriter;
import org.example.ofe.sample.evidence.internal.Finding;
import org.example.ofe.sample.evidence.internal.FindingKind;
import org.example.ofe.sample.evidence.internal.Part;
import org.example.ofe.sample.evidence.internal.Place;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.JsonString;
import org.openfitnessframework.off.core.json.JsonValue;
import org.openfitnessframework.off.core.model.ExecutionStatus;
import org.openfitnessframework.off.core.model.Outcome;
import org.openfitnessframework.off.core.model.RecordKind;
import org.openfitnessframework.off.core.model.ResultReason;
import org.openfitnessframework.off.core.value.TypedValue;
import org.openfitnessframework.off.core.value.ValueType;
import org.openfitnessframework.off.engine.spi.CheckContext;
import org.openfitnessframework.off.engine.spi.CheckResult;
import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteConnection;
import org.sqlite.SQLiteLimits;
import org.sqlite.SQLiteOpenMode;

/**
 * Reads a GeoPackage with the SQLite library of the engine. {@code row-count} measures the number
 * of rows and records which library was used and that writing, attaching and loading extensions are
 * refused. {@code numbers-only} tests whether every cell holds a number and writes evidence.
 */
public final class GeoPackageCheck extends CatalogCheck {

  private static final String ROW_COUNT = "https://example.org/defs/sample/row-count/1.0";
  private static final String UNREADABLE = "GEOPACKAGE_UNREADABLE";
  private static final String UNIT = "http://qudt.org/vocab/unit/UNITLESS";

  /** What {@code numbers-only} can find. */
  private enum Kind implements FindingKind {
    NOT_A_NUMBER("The cell does not hold a number."),
    SAME_IN_EVERY_ROW("The property {name} has the same value in every row.");

    private final String message;

    Kind(String message) {
      this.message = message;
    }

    @Override
    public String message() {
      return message;
    }
  }

  /** Creates the check. */
  public GeoPackageCheck() {}

  @Override
  public CheckResult execute(CheckContext context) throws IOException {
    Optional<EvidenceLimits> limits = EvidenceLimits.read(context.configuration());
    if (limits.isEmpty()) {
      return EvidenceLimits.invalidConfiguration(context);
    }
    Path file =
        context.files().isEmpty()
            ? context.snapshot()
            : context.snapshot().resolve(context.files().get(0));
    try (Connection connection = open(file)) {
      String table = table(connection);
      if (table == null || size(connection) > Files.size(file)) {
        return unreadable(context);
      }
      return is(context.definitionRef(), ROW_COUNT)
          ? rowCount(connection, table)
          : numbersOnly(context, connection, table, file, new EvidenceWriter(limits.get()));
    } catch (SQLException e) {
      return unreadable(context);
    }
  }

  private static CheckResult unreadable(CheckContext context) {
    List<String> limitation = List.of(UNREADABLE);
    return context.definition().kind() == RecordKind.TEST
        ? CheckResult.cantTell(ResultReason.INCONCLUSIVE).withLimitations(limitation)
        : CheckResult.measurement(ExecutionStatus.INCONCLUSIVE).withLimitations(limitation);
  }

  /** Read-only and unchanging, nothing attached; loading extensions is off by default. */
  private static Connection open(Path file) throws SQLException {
    SQLiteConfig config = new SQLiteConfig();
    config.setReadOnly(true);
    config.setOpenMode(SQLiteOpenMode.OPEN_URI);
    Connection connection =
        config.createConnection("jdbc:sqlite:" + uri(file) + "?mode=ro&immutable=1");
    try {
      connection.unwrap(SQLiteConnection.class).setLimit(SQLiteLimits.SQLITE_LIMIT_ATTACHED, 0);
      try (Statement statement = connection.createStatement()) {
        statement.execute("PRAGMA trusted_schema = OFF");
        statement.execute("PRAGMA query_only = ON");
      }
      return connection;
    } catch (SQLException e) {
      connection.close();
      throw e;
    }
  }

  /** The file as an SQLite URI: every byte that is not plain is escaped. */
  private static String uri(Path file) {
    StringBuilder uri = new StringBuilder("file:");
    String path = file.toAbsolutePath().normalize().toString().replace('\\', '/');
    if (!path.startsWith("/")) {
      uri.append('/');
    }
    for (byte b : path.getBytes(StandardCharsets.UTF_8)) {
      char c = (char) (b & 0xFF);
      if (c < 0x80 && (Character.isLetterOrDigit(c) || "/-._~:".indexOf(c) >= 0)) {
        uri.append(c);
      } else {
        uri.append('%').append(Character.forDigit(c >> 4, 16)).append(Character.forDigit(c & 15, 16));
      }
    }
    return uri.toString();
  }

  /** The first table with data, or {@code null} if this is no GeoPackage. */
  private static String table(Connection connection) throws SQLException {
    return first(
        connection,
        "SELECT table_name FROM gpkg_contents WHERE data_type IN ('features', 'attributes')");
  }

  /** The size the file must have by its own header. */
  private static long size(Connection connection) throws SQLException {
    return Long.parseLong(first(connection, "PRAGMA page_size"))
        * Long.parseLong(first(connection, "PRAGMA page_count"));
  }

  private static String first(Connection connection, String sql) throws SQLException {
    try (Statement statement = connection.createStatement();
        ResultSet rows = statement.executeQuery(sql)) {
      return rows.next() ? rows.getString(1) : null;
    }
  }

  private static CheckResult rowCount(Connection connection, String table) throws SQLException {
    String rows = first(connection, "SELECT count(*) FROM " + quote(table));
    Map<String, JsonValue> details = new LinkedHashMap<>();
    details.put("rows", new JsonString(rows));
    details.put("sqliteFrom", new JsonString(libraryIsInPlugin() ? "plug-in" : "engine"));
    details.put("sqliteJdbcVersion", new JsonString(libraryVersion()));
    details.put("sqliteVersion", new JsonString(first(connection, "SELECT sqlite_version()")));
    details.put(
        "write",
        new JsonString(attempt(connection, "DELETE FROM " + quote(table), "readonly database")));
    details.put(
        "attach",
        new JsonString(attempt(connection, "ATTACH ':memory:' AS other", "too many attached")));
    details.put(
        "extension",
        new JsonString(attempt(connection, "SELECT load_extension('other')", "not authorized")));
    return CheckResult.completed(new TypedValue(ValueType.INTEGER, rows, UNIT))
        .withDetails(new JsonObject(details));
  }

  /** The version of the library as its JAR names it, next to the classes this check uses. */
  private static String libraryVersion() {
    Properties properties = new Properties();
    try (InputStream in =
        SQLiteConfig.class.getResourceAsStream(
            "/META-INF/maven/org.xerial/sqlite-jdbc/pom.properties")) {
      if (in != null) {
        properties.load(in);
      }
    } catch (IOException e) {
      return "unreadable";
    }
    return properties.getProperty("version", "unknown");
  }

  private static boolean libraryIsInPlugin() {
    return SQLiteConfig.class.getClassLoader() == GeoPackageCheck.class.getClassLoader();
  }

  /** Runs what must be refused, and only accepts the refusal itself, not any other failure. */
  private static String attempt(Connection connection, String sql, String refusal) {
    try (Statement statement = connection.createStatement()) {
      statement.execute(sql);
      return "allowed";
    } catch (SQLException e) {
      return String.valueOf(e.getMessage()).contains(refusal) ? "refused" : "failed otherwise";
    }
  }

  private static CheckResult numbersOnly(
      CheckContext context, Connection connection, String table, Path file, EvidenceWriter evidence)
      throws SQLException, IOException {
    List<String> columns = new ArrayList<>();
    try (Statement statement = connection.createStatement();
        ResultSet rows = statement.executeQuery("PRAGMA table_info(" + quote(table) + ")")) {
      while (rows.next()) {
        columns.add(rows.getString("name"));
      }
    }
    Place place =
        Place.file(
                context.files().isEmpty() ? file.getFileName().toString() : context.files().get(0))
            .type(table);
    for (String column : columns) {
      String name = quote(column);
      try (Statement statement = connection.createStatement();
          ResultSet rows =
              statement.executeQuery(
                  "SELECT rowid, typeof(" + name + ") FROM " + quote(table) + " ORDER BY rowid")) {
        while (rows.next()) {
          switch (rows.getString(2)) {
            case "integer", "real" -> evidence.met();
            case "null" -> evidence.notAssessable();
            default ->
                evidence.gap(
                    Finding.of(
                        Kind.NOT_A_NUMBER,
                        place.property(column).object(Part.row(rows.getLong(1)))));
          }
        }
      }
      String distinct =
          first(connection, "SELECT count(DISTINCT " + name + ") FROM " + quote(table));
      if ("1".equals(distinct)) {
        evidence.hint(
            Finding.of(Kind.SAME_IN_EVERY_ROW, place.property(column), Part.name(column)));
      }
    }
    EvidenceWriter.Counts counts = evidence.counts();
    boolean met = counts.total() == counts.met() + counts.notAssessable();
    return CheckResult.test(met ? Outcome.PASSED : Outcome.FAILED)
        .withEvidence(List.of(evidence.write(context)));
  }

  private static String quote(String identifier) {
    return '"' + identifier.replace("\"", "\"\"") + '"';
  }
}
