package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Part;
import org.sqlite.ProgressHandler;
import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteConnection;
import org.sqlite.SQLiteLimits;
import org.sqlite.SQLiteOpenMode;

/**
 * A GeoPackage, read with the SQLite library of the engine: read-only and unchanging, nothing
 * attached, no extensions, no trusted schema. Only tables are read, never views, because a view
 * runs a query of the file. Of binary columns only geometries are loaded, and only their first
 * bytes unless a check needs their positions.
 */
final class GeoPackageFile implements DataFile {

  /** The most columns of a table. */
  static final int MAX_COLUMNS = 1_000;

  /** How many steps SQLite works before it asks whether to go on; a fraction of a second. */
  private static final int STEPS = 100_000;

  /** Header, largest envelope, and the byte order and type of the geometry. */
  private static final int GEOMETRY_START = 8 + 64 + 5;

  /** The most bytes of a geometry whose positions are read. */
  static final int MAX_GEOMETRY = 1 << 24;

  private static final int[] ENVELOPE = {0, 32, 48, 48, 64};

  /** The same spaces as in XML. */
  private static final String SPACES = "char(32, 9, 10, 13)";

  private enum Held {
    TABLE,
    VIEW
  }

  private static final class Column extends Slot {
    private final String name;

    Column(String name) {
      this.name = name;
    }

    @Override
    String path() {
      return name;
    }

    @Override
    List<String> names() {
      return List.of(name);
    }
  }

  private final Connection connection;
  private final String name;
  private final Positions positions;
  private final Map<String, Held> tables = new TreeMap<>();
  private final Set<String> virtual = new HashSet<>();
  private final Set<String> listed = new HashSet<>();
  private final Set<String> otherContents = new HashSet<>();
  private final Map<String, Table> types = new LinkedHashMap<>();
  private final Map<Integer, Integer> systems = new HashMap<>();

  private GeoPackageFile(Connection connection, String name, Positions positions) {
    this.connection = connection;
    this.name = name;
    this.positions = positions;
  }

  static GeoPackageFile open(Path path, String name, Positions positions)
      throws StopReading, InterruptedException {
    GeoPackageFile file = null;
    try {
      file = new GeoPackageFile(connect(path), name, positions);
      file.readContents(path);
      return file;
    } catch (SQLException | IOException e) {
      if (file != null) {
        file.close();
      }
      throw stop();
    }
  }

  /** What an error of SQLite means: an interruption, or a file that cannot be read. */
  private static StopReading stop() throws InterruptedException {
    if (Thread.interrupted()) {
      throw new InterruptedException("reading was interrupted");
    }
    return new StopReading(DataRule.UNREADABLE, 0, 0);
  }

  static Connection connect(Path path) throws SQLException {
    SQLiteConfig config = new SQLiteConfig();
    config.setReadOnly(true);
    config.setOpenMode(SQLiteOpenMode.OPEN_URI);
    Connection connection =
        config.createConnection("jdbc:sqlite:" + uri(path) + "?mode=ro&immutable=1");
    try {
      connection.unwrap(SQLiteConnection.class).setLimit(SQLiteLimits.SQLITE_LIMIT_ATTACHED, 0);
      try (Statement statement = connection.createStatement()) {
        statement.execute("PRAGMA trusted_schema = OFF");
        statement.execute("PRAGMA query_only = ON");
        statement.execute("PRAGMA cell_size_check = ON");
        statement.execute("PRAGMA temp_store = MEMORY");
      }
      ProgressHandler.setHandler(
          connection,
          STEPS,
          new ProgressHandler() {
            @Override
            protected int progress() {
              return Thread.currentThread().isInterrupted() ? 1 : 0;
            }
          });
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
    for (byte b : path.getBytes(UTF_8)) {
      char c = (char) (b & 0xFF);
      if (c < 0x80 && (Character.isLetterOrDigit(c) || "/-._~:".indexOf(c) >= 0)) {
        uri.append(c);
      } else {
        uri.append('%');
        uri.append(Character.forDigit(c >> 4, 16)).append(Character.forDigit(c & 15, 16));
      }
    }
    return uri.toString();
  }

  private static String lower(String text) {
    return text.toLowerCase(Locale.ROOT);
  }

  private static String quote(String identifier) {
    return '"' + identifier.replace("\"", "\"\"") + '"';
  }

  /** What is done with each row of a query. */
  private interface Row {
    void read(ResultSet row) throws SQLException, StopReading;
  }

  private void each(String sql, @Nullable String parameter, Row row)
      throws SQLException, StopReading {
    try (PreparedStatement statement = connection.prepareStatement(sql)) {
      if (parameter != null) {
        statement.setString(1, parameter);
      }
      try (ResultSet rows = statement.executeQuery()) {
        while (rows.next()) {
          row.read(rows);
        }
      }
    }
  }

  private void readContents(Path path) throws SQLException, IOException {
    long[] size = {1};
    each("PRAGMA page_size", null, row -> size[0] *= row.getLong(1));
    each("PRAGMA page_count", null, row -> size[0] *= row.getLong(1));
    if (size[0] > Files.size(path)) {
      throw new SQLException("the file is cut off");
    }
    each(
        "SELECT name, type, rootpage FROM sqlite_schema WHERE type IN ('table', 'view')",
        null,
        row -> {
          boolean holdsRows = row.getString(2).equals("table") && row.getLong(3) > 0;
          tables.put(row.getString(1), holdsRows ? Held.TABLE : Held.VIEW);
          if (row.getString(2).equals("table") && !holdsRows) {
            virtual.add(row.getString(1));
          }
        });
    if (tables.get("gpkg_contents") != Held.TABLE) {
      throw new SQLException("the table of contents is missing");
    }
    each(
        "SELECT table_name, data_type FROM gpkg_contents",
        null,
        row -> {
          String table = lower(String.valueOf(row.getString(1)));
          String kind = String.valueOf(row.getString(2));
          boolean isType = kind.equals("features") || kind.equals("attributes");
          (isType ? listed : otherContents).add(table);
        });
  }

  @Override
  public @Nullable TypeReading type(String source, DataErrors errors, DataErrors.Spot spot)
      throws StopReading, InterruptedException {
    Table known = types.get(source);
    if (known != null) {
      return known;
    }
    Held held = tables.get(source);
    if (held == null) {
      errors.add(DataRule.TABLE, spot, Part.name(source));
      return null;
    }
    if (held == Held.VIEW) {
      errors.add(DataRule.VIEW, spot, Part.name(source));
      return null;
    }
    if (!listed.contains(lower(source))) {
      errors.add(DataRule.TABLE_NOT_LISTED, spot, Part.name(source));
      return null;
    }
    try {
      Table table = new Table(source);
      types.put(source, table);
      return table;
    } catch (SQLException e) {
      throw stop();
    }
  }

  @Override
  public @Nullable DataRule missing(TypeReading type) {
    return null;
  }

  @Override
  public void scan(Set<TypeReading> wanted, Objects objects)
      throws StopReading, InterruptedException {
    try {
      for (TypeReading type : wanted) {
        ((Table) type).scan(objects);
      }
    } catch (SQLException e) {
      throw stop();
    }
  }

  @Override
  public List<Undescribed> undescribed() throws StopReading, InterruptedException {
    List<Undescribed> result = new ArrayList<>();
    try {
      for (Map.Entry<String, Held> e : tables.entrySet()) {
        String table = e.getKey();
        boolean isListed = listed.contains(lower(table));
        if (types.containsKey(table) || isInternal(table)) {
          continue;
        }
        if (isListed && e.getValue() == Held.TABLE) {
          long[] rows = {0};
          // not count(*): SQLite would do it in one step that cannot be interrupted
          each(
              "SELECT coalesce(sum(1), 0) FROM " + quote(table),
              null,
              row -> rows[0] = row.getLong(1));
          result.add(new Undescribed(table, OptionalLong.of(rows[0])));
        } else if (isListed
            || (e.getValue() == Held.TABLE && !otherContents.contains(lower(table)))) {
          result.add(new Undescribed(table, OptionalLong.empty()));
        }
      }
      return result;
    } catch (SQLException e) {
      throw stop();
    }
  }

  /** Tables of the GeoPackage, of SQLite and of indexes. */
  private boolean isInternal(String table) {
    String lower = lower(table);
    return lower.startsWith("gpkg_")
        || lower.startsWith("sqlite_")
        || lower.startsWith("rtree_")
        || virtual.stream().anyMatch(v -> table.startsWith(v + "_"));
  }

  /** The EPSG code of an entry in the table of reference systems. */
  private int system(int id) throws SQLException, StopReading {
    Integer known = systems.get(id);
    if (known == null) {
      int[] code = {Slot.UNKNOWN_SYSTEM};
      if (tables.get("gpkg_spatial_ref_sys") == Held.TABLE) {
        each(
            "SELECT organization, organization_coordsys_id FROM gpkg_spatial_ref_sys"
                + " WHERE srs_id = "
                + id,
            null,
            row -> {
              if ("epsg".equals(lower(String.valueOf(row.getString(1)).strip()))) {
                code[0] = Epsg.number(String.valueOf(row.getString(2)));
              }
            });
      }
      known = code[0];
      systems.put(id, known);
    }
    return known;
  }

  @Override
  public void close() {
    try {
      connection.close();
    } catch (SQLException e) {
      // everything has been read, and nothing was written
    }
  }

  /** A table. */
  private final class Table extends TypeReading {

    private final List<Column> columns = new ArrayList<>();
    private final Map<String, String> nameBySimilar = new HashMap<>();
    private final Set<Slot> used = new LinkedHashSet<>();
    private final String rowNumber;
    private final String keyColumn;

    Table(String source) throws SQLException, StopReading {
      super(name, source);
      checkName(source, null);
      Set<String> geometries = new HashSet<>();
      if (tables.get("gpkg_geometry_columns") == Held.TABLE) {
        each(
            "SELECT column_name FROM gpkg_geometry_columns WHERE lower(table_name) = lower(?)",
            source,
            row -> geometries.add(lower(String.valueOf(row.getString(1)))));
      }
      List<String> keys = new ArrayList<>();
      List<Slot> numbers = new ArrayList<>();
      each(
          "SELECT name, pk, type FROM pragma_table_xinfo(?)",
          source,
          row -> {
            String column = row.getString(1);
            if (columns.size() == MAX_COLUMNS) {
              throw new StopReading(DataRule.LIMIT_ELEMENTS, source, null);
            }
            checkName(source, column);
            Column slot = new Column(column);
            slot.markFound();
            if (geometries.contains(lower(column))) {
              slot.expectGeometry();
            }
            columns.add(slot);
            nameBySimilar.putIfAbsent(similar(column), column);
            if (row.getInt(2) > 0) {
              keys.add(column);
              // the rule by which SQLite finds a column of whole numbers
              if (lower(String.valueOf(row.getString(3))).contains("int")) {
                numbers.add(slot);
              }
            }
          });
      each(
          "SELECT 1 FROM pragma_table_list(?) WHERE wr = 1",
          source,
          row -> {
            throw new StopReading(DataRule.NO_ROW_NUMBER, source, null);
          });
      rowNumber = rowNumber();
      if (keys.size() == 1) {
        numbers.forEach(Slot::markRowNumber);
      }
      keyColumn = keys.size() == 1 ? quote(keys.getFirst()) : rowNumber;
    }

    private void checkName(String table, @Nullable String column) throws StopReading {
      String checked = column == null ? table : column;
      if (checked.codePointCount(0, checked.length()) > Limit.NAME_LENGTH.value()) {
        throw new StopReading(DataRule.LIMIT_NAME, table, column);
      }
    }

    /**
     * A name of the row number that no column hides; a column would put its values into addresses.
     */
    private String rowNumber() throws StopReading {
      for (String candidate : List.of("rowid", "_rowid_", "oid")) {
        if (columns.stream().noneMatch(c -> lower(c.path()).equals(candidate))) {
          return candidate;
        }
      }
      throw new StopReading(DataRule.NO_ROW_NUMBER, source(), null);
    }

    @Override
    List<String> names() {
      return List.of(source());
    }

    private static String similar(String name) {
      return lower(name).replaceAll("[^\\p{L}\\p{N}]", "");
    }

    @Override
    @Nullable Slot find(String written, DataErrors errors, DataErrors.Spot spot) {
      for (Column column : columns) {
        if (column.path().equals(written)) {
          used.add(column);
          return column;
        }
      }
      String other = nameBySimilar.get(similar(written));
      if (other == null) {
        errors.add(DataRule.COLUMN, spot, Part.name(source()));
      } else {
        errors.add(DataRule.COLUMN_SIMILAR, spot, Part.name(source()), Part.name(other));
      }
      return null;
    }

    @Override
    @Nullable Slot containerOf(Slot slot) {
      return null;
    }

    /** Key columns exist only in a GeoPackage, also in another one. */
    @Override
    boolean canLinkTo(TypeReading target) {
      return target instanceof Table;
    }

    @Override
    Collection<Column> current() {
      return columns;
    }

    @Override
    List<String> neverFound() {
      return List.of();
    }

    @Override
    List<ElementView> elements() {
      Set<Slot> all = new LinkedHashSet<>(used);
      all.addAll(columns);
      return all.stream().map(c -> c.view(null, objects(), List.of(), List.of())).toList();
    }

    /**
     * One expression per column. Texts that are needed come as texts; otherwise a number says
     * whether the column is empty (0), has a value (1), or a text that is too long (2). A needed
     * text that is too long or a binary value gives that number as a binary value.
     */
    private String expression(Slot slot, String c) {
      String column = "typeof(" + c + ")";
      String max = Integer.toString(Limit.VALUE_LENGTH.value());
      String tooLong =
          column
              + " = 'text' AND octet_length("
              + c
              + ") > "
              + max
              + " AND length("
              + c
              + ") > "
              + max;
      String filled = "trim(" + c + ", " + SPACES + ") <> ''";
      String cases =
          "CASE WHEN " + column + " = 'null' THEN NULL WHEN " + column + " = 'blob' THEN ";
      if (slot.geometryExpected()) {
        return cases
            + (positions == Positions.IGNORED
                ? "substr(" + c + ", 1, " + Integer.toString(GEOMETRY_START) + ")"
                : "CASE WHEN length(" + c + ") > " + MAX_GEOMETRY + " THEN 'x' ELSE " + c + " END")
            + (" WHEN " + column + " <> 'text' OR " + filled + " THEN x'00' END");
      }
      if (slot.readsText()) {
        return cases
            + ("CASE WHEN length(" + c + ") > 0 THEN x'01' END")
            + (" WHEN " + tooLong + " THEN x'02' ELSE CAST(" + c + " AS TEXT) END");
      }
      return cases
          + ("length(" + c + ") > 0 WHEN " + tooLong + " THEN 2")
          + (" WHEN " + column + " = 'text' THEN " + filled + " ELSE 1 END");
    }

    /**
     * A key in the form in which links are compared. A whole number has no decimals, so that the
     * number 1.0 finds the key 1; a text stays as it is.
     */
    private static String key(String c) {
      String whole = "CAST(" + c + " AS INTEGER)";
      return ("CAST(CASE WHEN typeof(" + c + ") = 'real' AND " + c + " = " + whole)
          + (" THEN " + whole + " ELSE " + c + " END AS TEXT)");
    }

    /** Whether its values are keys, its own or those of other objects. */
    private static boolean isCompared(Column column) {
      return column.keepsLinks() || column.keepsKeys() || column.keepsTargets();
    }

    /** The row number, the key, one value per column, then one key per column with keys. */
    private String query() {
      StringBuilder outer = new StringBuilder("SELECT r, ").append(key("k"));
      StringBuilder links = new StringBuilder();
      StringBuilder inner = new StringBuilder("SELECT ");
      inner.append(rowNumber).append(" AS r, ").append(keyColumn).append(" AS k");
      for (int i = 0; i < columns.size(); i++) {
        outer.append(",\n").append(expression(columns.get(i), "c" + i));
        inner.append(", ").append(quote(columns.get(i).path())).append(" AS c").append(i);
        if (isCompared(columns.get(i))) {
          links.append(",\n").append(key("c" + i));
        }
      }
      return outer.append(links) + "\nFROM (" + inner + " FROM " + quote(source()) + ") ORDER BY r";
    }

    void scan(Objects objects) throws SQLException, StopReading {
      // as in the query: an element may stop counting its values while rows are read
      boolean[] texts = new boolean[columns.size()];
      for (int i = 0; i < texts.length; i++) {
        texts[i] = columns.get(i).readsText();
      }
      each(
          query(),
          null,
          row -> {
            long length = 0;
            int link = columns.size() + 3;
            for (int i = 0; i < columns.size(); i++) {
              Column slot = columns.get(i);
              slot.clear();
              if (slot.geometryExpected()) {
                Object start = row.getObject(i + 3);
                if (start instanceof String) {
                  throw stop(DataRule.LIMIT_GEOMETRY, slot, row.getLong(1));
                }
                if (start instanceof byte[] bytes) {
                  geometry(bytes, slot, row.getLong(1));
                }
              } else if (texts[i]) {
                length += text(row.getObject(i + 3), slot);
              } else {
                mark(row.getInt(i + 3), slot);
              }
              if (isCompared(slot)) {
                if (!slot.texts().isEmpty()) {
                  String key = Xml.trim(row.getString(link));
                  if (slot.keepsLinks()) {
                    slot.addLink(key);
                  }
                  if (slot.keepsKeys()) {
                    slot.addKey(key);
                  }
                  if (slot.keepsTargets()) {
                    slot.addTarget(key);
                  }
                }
                link++;
              }
            }
            if (length > Limit.VALUE_LENGTH.value()) {
              throw new StopReading(DataRule.LIMIT_OBJECT_TEXT, source(), null);
            }
            String key = row.getString(2);
            objects.object(this, Part.row(row.getLong(1)), key == null ? null : Xml.trim(key));
          });
    }

    private void mark(int state, Column slot) throws StopReading {
      if (state == 2) {
        throw new StopReading(DataRule.LIMIT_TEXT, source(), slot.path());
      }
      if (state == 1) {
        slot.markValue();
      }
    }

    /** Takes over a text and returns its length if it is kept. */
    private int text(@Nullable Object value, Column slot) throws StopReading {
      if (value instanceof byte[] state) {
        mark(state[0], slot);
        return 0;
      }
      if (value == null) {
        return 0;
      }
      String text = Xml.trim(value.toString());
      if (text.isEmpty()) {
        if (slot.keepsLinks()) {
          slot.addLink("");
        }
        return 0;
      }
      slot.markValue();
      slot.compare(text);
      if (!slot.needsWholeText()) {
        return 0;
      }
      slot.addText(text);
      return text.length();
    }

    private StopReading stop(DataRule rule, Slot slot, long row) {
      return new StopReading(rule, 0, 0, source(), slot.path(), row);
    }

    /** Reads the header of a geometry, the type that follows it and, if needed, its positions. */
    private void geometry(byte[] start, Slot slot, long row) throws SQLException, StopReading {
      GeometryType type = GeometryType.OTHER;
      int system = Slot.UNKNOWN_SYSTEM;
      ByteBuffer content = null;
      if (start.length == 0) {
        return;
      }
      if (start.length >= 8 && start[0] == 'G' && start[1] == 'P') {
        int flags = start[3];
        if ((flags & 0x10) != 0) {
          return;
        }
        ByteBuffer bytes = ByteBuffer.wrap(start);
        bytes.order((flags & 1) == 1 ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN);
        system = system(bytes.getInt(4));
        int envelope = (flags >> 1) & 7;
        int at = envelope < ENVELOPE.length ? 8 + ENVELOPE[envelope] : start.length;
        boolean isExtended = (flags & 0x20) != 0;
        if (!isExtended && at + 5 <= start.length) {
          bytes.order(start[at] == 1 ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN);
          type = GeometryType.ofWkb(bytes.getInt(at + 1));
        }
        content = isExtended ? null : bytes.position(Math.min(at, start.length));
      }
      slot.markValue();
      slot.addGeometry(type, Set.of(system));
      if (positions != Positions.IGNORED) {
        Supplier<StopReading> damaged = () -> stop(DataRule.POSITION, slot, row);
        PositionCollector collector =
            new PositionCollector(type, positions == Positions.CONVERTED, damaged);
        CommonSystem supported = CommonSystem.of(system);
        if (supported != null && content != null) {
          WkbPositions.read(content, supported, collector, damaged);
        }
        slot.addLocated(collector.result(Set.of(system)));
      }
    }
  }
}
