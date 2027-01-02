package org.openfitnessframework.off.checks.interoperability.crossing;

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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.Data;

/**
 * Two networks with 100,000 links of 20 positions each, one as GML in degrees and one as GeoPackage
 * in UTM, and 1,000 crossings (PROJ-12 AC-19). Each network is one chain of links that comes to a
 * crossing 100 links later. Each link has a class on itself (PROJ-13 AC-14).
 */
class CrossingsSizeTest {

  private static final int LINKS = 100_000;
  private static final int CROSSINGS = 1_000;
  private static final int LINKS_PER_CROSSING = LINKS / CROSSINGS;
  private static final int POSITIONS = 20;
  private static final int SECONDS = 120;
  private static final int RUNS = 3;
  private static final double MERIDIAN = 9;

  @TempDir Path root;

  /** On the meridian of the zone, so that both formats can state the same place. */
  private static double latitude(int crossing) {
    return 47 + crossing * 0.005;
  }

  /** The length of the meridian from the equator, on the map of the zone. */
  private static double northing(double latitude) {
    double phi = Math.toRadians(latitude);
    double a = 6_378_137;
    double e2 = 0.00669438002290;
    double e4 = e2 * e2;
    double e6 = e4 * e2;
    double length =
        (1 - e2 / 4 - 3 * e4 / 64 - 5 * e6 / 256) * phi
            - (3 * e2 / 8 + 3 * e4 / 32 + 45 * e6 / 1024) * Math.sin(2 * phi)
            + (15 * e4 / 256 + 45 * e6 / 1024) * Math.sin(4 * phi)
            - (35 * e6 / 3072) * Math.sin(6 * phi);
    return 0.9996 * a * length;
  }

  private Path folder(String name, String file, String source) throws Exception {
    Path folder = Files.createDirectories(root.resolve("data").resolve(name));
    Data.write(folder.resolve("m.json"), Crossings.CLASS_MODEL);
    String entry = Crossings.classEntry(file, source);
    Data.description(folder, file.endsWith("gml") ? entry : entry.replace("t:", ""));
    return folder;
  }

  private void gml() throws Exception {
    Path file = folder("one", "a.gml", "t:T").resolve("a.gml");
    try (Writer out = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
      out.write(Data.GML_START);
      for (int i = 0; i < LINKS; i++) {
        boolean isLast = i % LINKS_PER_CROSSING == LINKS_PER_CROSSING - 1;
        double latitude = latitude(i / LINKS_PER_CROSSING);
        double longitude = MERIDIAN + (isLast ? 0 : 0.1 + i % LINKS_PER_CROSSING * 0.001);
        out.write("<c:member><t:T gml:id='L" + i + "'><t:g><gml:LineString");
        out.write(" srsName='http://www.opengis.net/def/crs/EPSG/0/4258'><gml:posList>");
        for (int j = 0; j < POSITIONS; j++) {
          out.write(String.format(Locale.ROOT, "%.8f %.8f ", latitude, longitude + j * 0.0002));
        }
        out.write("</gml:posList></gml:LineString></t:g><t:a xlink:href='#node-" + i + "'/>");
        out.write("<t:b xlink:href='#node-" + (i + 1) + "'/><t:c>");
        out.write(
            (i % 2 == 0 ? "1" : "http://example.org/codes/low") + "</t:c></t:T></c:member>\n");
      }
      out.write("</c:C>");
    }
  }

  private void geoPackage() throws Exception {
    Path file = folder("two", "b.gpkg", "T").resolve("b.gpkg");
    Data.geoPackage(
        file,
        "CREATE TABLE T (fid INTEGER PRIMARY KEY, a INTEGER, b INTEGER, c TEXT, g BLOB)",
        Data.listed("T"),
        "INSERT INTO gpkg_geometry_columns VALUES ('T', 'g', 7)");
    try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + file);
        PreparedStatement insert =
            connection.prepareStatement("INSERT INTO T VALUES (NULL, ?, ?, ?, ?)")) {
      connection.setAutoCommit(false);
      double[] line = new double[2 * POSITIONS];
      for (int i = 0; i < LINKS; i++) {
        boolean isLast = i % LINKS_PER_CROSSING == LINKS_PER_CROSSING - 1;
        int crossing = i / LINKS_PER_CROSSING;
        // every tenth crossing has a gap of about 10 m
        double east = 500_000 - (crossing % 10 == 0 ? 10 : 0);
        double north = northing(latitude(crossing));
        for (int j = 0; j < POSITIONS; j++) {
          line[2 * j] = east - (isLast ? 0 : 5_000 + i % LINKS_PER_CROSSING * 50) - j * 12;
          line[2 * j + 1] = north;
        }
        insert.setInt(1, i);
        insert.setInt(2, i + 1);
        String literal = Data.geometry(7, Data.line(line));
        // the class at every tenth crossing has no shared meaning
        insert.setString(3, isLast && crossing % 10 == 0 ? "99" : "1");
        insert.setBytes(4, HexFormat.of().parseHex(literal, 2, literal.length() - 1));
        insert.addBatch();
        if (i % 10_000 == 9_999) {
          insert.executeBatch();
        }
      }
      connection.commit();
    }
  }

  private Path list() {
    StringBuilder features = new StringBuilder();
    for (int i = 0; i < CROSSINGS; i++) {
      features.append(
          String.format(
              Locale.ROOT,
              "%s{\"type\":\"Feature\",\"id\":\"c%d\",\"properties\":null,\"geometry\":"
                  + "{\"type\":\"Point\",\"coordinates\":[%.7f,%.7f]}}",
              i == 0 ? "" : ",",
              i,
              MERIDIAN,
              latitude(i)));
    }
    Path file = root.resolve("list.json");
    Data.write(file, Crossings.listOf(features.toString()));
    return file;
  }

  @Test
  void isMeasuredWithin120SecondsAnd256MiB() throws Exception {
    gml();
    geoPackage();
    Path list = list();
    measure("connected-crossings", "PROJ-12 AC-19", list);
    measure("comparable-crossing-classes", "PROJ-13 AC-14", list);
  }

  private void measure(String check, String criterion, Path list) throws Exception {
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
                  CrossingsSizeRun.class.getName(),
                  root.resolve("data").toString(),
                  list.toString(),
                  output.toString(),
                  check)
              .redirectErrorStream(true)
              .redirectOutput(log.toFile())
              .start();
      int exit = process.waitFor();
      String text = Files.readString(log);
      assertThat(exit).as(text).isZero();
      assertThat(text).contains("value=0.9,");
      times[run] =
          text.lines()
              .filter(l -> l.startsWith("milliseconds="))
              .mapToLong(l -> Long.parseLong(l.substring(l.indexOf('=') + 1)))
              .findFirst()
              .orElseThrow();
    }
    System.out.println(criterion + ": " + Arrays.toString(times) + " ms with 256 MiB of heap");
    Arrays.sort(times);
    assertThat(times[RUNS / 2]).isLessThanOrEqualTo(SECONDS * 1000L);
  }
}
