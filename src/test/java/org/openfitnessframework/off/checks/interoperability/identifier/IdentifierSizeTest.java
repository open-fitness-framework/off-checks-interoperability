package org.openfitnessframework.off.checks.interoperability.identifier;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.Data;

/** 100,000 objects with composed identifiers of 100 characters and a prefix (PROJ-6 AC-15). */
class IdentifierSizeTest {

  private static final int OBJECTS = 100_000;
  private static final int SECONDS = 90;
  private static final int RUNS = 3;

  /** With a slash and a number of six digits it has 100 characters. */
  private static final String FIRST = "district-".repeat(11).substring(0, 93);

  @TempDir Path root;

  @ParameterizedTest
  @ValueSource(strings = {"geopackage", "gml"})
  void isMeasuredWithin90SecondsAnd256MiB(String format) throws Exception {
    Path folder = Files.createDirectory(root.resolve(format));
    boolean isGml = format.equals("gml");
    String p = isGml ? "t:" : "";
    Data.model(folder, "\"id\": { \"type\": \"string\", \"x-ogc-role\": \"id\" }");
    Data.description(
        folder,
        Data.type(
            "a.data",
            p + "T",
            ", \"model\": \"m.json\", \"properties\": { \"id\": { \"from\": [\"%1$sa\", \"%1$sb\"],"
                    .formatted(p)
                + " \"separator\": \"/\", \"prefix\": \"https://data.example.org/things/\" } }"));
    if (isGml) {
      gml(folder.resolve("a.data"));
    } else {
      Data.geoPackage(
          folder.resolve("a.data"),
          "CREATE TABLE T (fid INTEGER PRIMARY KEY, a TEXT, b INTEGER)",
          Data.listed("T"),
          ("WITH RECURSIVE n(i) AS (SELECT 1 UNION ALL SELECT i + 1 FROM n LIMIT %d) INSERT INTO T"
                  + " SELECT i, '%s', 100000 + i - (i = %d) FROM n")
              .formatted(OBJECTS, FIRST, OBJECTS));
    }
    long[] times = new long[RUNS];
    for (int run = 0; run < RUNS; run++) {
      Path output = Files.createDirectory(root.resolve("run" + run));
      Path log = output.resolve("log.txt");
      Process process =
          new ProcessBuilder(
                  Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                  "-Xmx256m",
                  "-cp",
                  System.getProperty("java.class.path"),
                  IdentifierSizeRun.class.getName(),
                  folder.toString(),
                  output.toString())
              .redirectErrorStream(true)
              .redirectOutput(log.toFile())
              .start();
      int exit = process.waitFor();
      String text = Files.readString(log);
      assertThat(exit).as(text).isZero();
      // the last two objects have the same identifier
      assertThat(text).contains("value=0.99998,", "100000", "99998");
      times[run] =
          text.lines()
              .filter(l -> l.startsWith("milliseconds="))
              .mapToLong(l -> Long.parseLong(l.substring(l.indexOf('=') + 1)))
              .findFirst()
              .orElseThrow();
    }
    System.out.println(
        "PROJ-6 AC-15 " + format + ": " + Arrays.toString(times) + " ms with 256 MiB of heap");
    Arrays.sort(times);
    assertThat(times[RUNS / 2]).isLessThanOrEqualTo(SECONDS * 1000L);
  }

  private static void gml(Path file) throws Exception {
    try (Writer out = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
      out.write(Data.GML_START);
      for (int i = 1; i <= OBJECTS; i++) {
        int number = 100_000 + (i == OBJECTS ? i - 1 : i);
        out.write(
            ("<c:member><t:T gml:id='i" + i + "'><t:a>" + FIRST + "</t:a><t:b>" + number)
                + "</t:b></t:T></c:member>\n");
      }
      out.write("</c:C>");
    }
  }
}
