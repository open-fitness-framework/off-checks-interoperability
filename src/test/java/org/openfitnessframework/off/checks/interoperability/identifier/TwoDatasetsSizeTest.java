package org.openfitnessframework.off.checks.interoperability.identifier;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Locale;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.Data;

/**
 * Two datasets with 100,000 lines of 20 positions each, one as GeoPackage in UTM and one as GML in
 * degrees (PROJ-11 AC-18).
 */
class TwoDatasetsSizeTest {

  private static final int OBJECTS = 100_000;
  private static final int POSITIONS = 20;
  private static final int SECONDS = 120;
  private static final int RUNS = 3;

  @TempDir static Path root;

  private static Path data = Path.of("");

  @BeforeAll
  static void generate() throws Exception {
    data = Files.createDirectory(root.resolve("data"));
    Path geoPackage = Files.createDirectory(data.resolve("one"));
    describe(geoPackage, "T", "n", "one/");
    Data.geoPackage(
        geoPackage.resolve("a.data"),
        "CREATE TABLE T (fid INTEGER PRIMARY KEY, n INTEGER, g BLOB)",
        Data.listed("T"),
        "INSERT INTO gpkg_geometry_columns VALUES ('T', 'g', 7)");
    try (Connection connection =
            DriverManager.getConnection("jdbc:sqlite:" + geoPackage.resolve("a.data"));
        PreparedStatement insert =
            connection.prepareStatement("INSERT INTO T VALUES (NULL, ?, ?)")) {
      connection.setAutoCommit(false);
      double[] line = new double[2 * POSITIONS];
      for (int i = 1; i <= OBJECTS; i++) {
        for (int j = 0; j < POSITIONS; j++) {
          line[2 * j] = 300_000 + i * 4 + j * 11.123;
          line[2 * j + 1] = 5_300_000 + i * 7 + j * 9.456;
        }
        insert.setInt(1, i);
        String literal = Data.geometry(7, Data.line(line));
        insert.setBytes(2, HexFormat.of().parseHex(literal, 2, literal.length() - 1));
        insert.addBatch();
        if (i % 10_000 == 0) {
          insert.executeBatch();
        }
      }
      connection.commit();
    }
    Path gml = Files.createDirectory(data.resolve("two"));
    describe(gml, "t:T", "t:n", "two/");
    try (Writer out = Files.newBufferedWriter(gml.resolve("a.data"), StandardCharsets.UTF_8)) {
      out.write(Data.GML_START);
      for (int i = 1; i <= OBJECTS; i++) {
        out.write("<c:member><t:T gml:id='i" + i + "'><t:n>" + i + "</t:n><t:g><gml:LineString");
        out.write(" srsName='http://www.opengis.net/def/crs/EPSG/0/4258'><gml:posList>");
        for (int j = 0; j < POSITIONS; j++) {
          double latitude = 47 + i * 0.00005 + j * 0.0001;
          double longitude = 9 + i * 0.00003 + j * 0.0002;
          out.write(String.format(Locale.ROOT, "%.7f %.7f ", latitude, longitude));
        }
        out.write("</gml:posList></gml:LineString></t:g></t:T></c:member>\n");
      }
      out.write("</c:C>");
    }
  }

  private static void describe(Path folder, String source, String identifier, String prefix) {
    Data.description(
        folder,
        Data.type(
            "a.data",
            source,
            (", \"additions\": { \"%s\": { \"type\": \"string\", \"x-ogc-role\": \"id\","
                    + " \"prefix\": \"%s\" } }")
                .formatted(identifier, prefix)));
  }

  @ParameterizedTest
  @ValueSource(strings = {"common", "combined"})
  void isMeasuredWithin120SecondsAnd256MiB(String check) throws Exception {
    long[] times = new long[RUNS];
    for (int run = 0; run < RUNS; run++) {
      Path output = Files.createDirectory(root.resolve(check + run));
      Path log = output.resolve("log.txt");
      Process process =
          new ProcessBuilder(
                  Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                  "-Xmx256m",
                  "-cp",
                  System.getProperty("java.class.path"),
                  TwoDatasetsSizeRun.class.getName(),
                  check,
                  data.toString(),
                  output.toString())
              .redirectErrorStream(true)
              .redirectOutput(log.toFile())
              .start();
      int exit = process.waitFor();
      String text = Files.readString(log);
      assertThat(exit).as(text).isZero();
      assertThat(text).contains("value=1,").contains("200000");
      times[run] =
          text.lines()
              .filter(l -> l.startsWith("milliseconds="))
              .mapToLong(l -> Long.parseLong(l.substring(l.indexOf('=') + 1)))
              .findFirst()
              .orElseThrow();
    }
    System.out.println(
        "PROJ-11 AC-18 " + check + ": " + Arrays.toString(times) + " ms with 256 MiB of heap");
    Arrays.sort(times);
    assertThat(times[RUNS / 2]).isLessThanOrEqualTo(SECONDS * 1000L);
  }
}
