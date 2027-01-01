package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.openfitnessframework.off.engine.spi.CheckContext;

/** 100,000 objects with 10 elements each: time and memory of reading, and how it is stopped. */
class SizeTest {

  private static final int OBJECTS = 100_000;
  private static final int SECONDS = 60;
  private static final int RUNS = 3;

  @TempDir static Path root;

  /** Every object points to the next one, so that all have a linked value. */
  @BeforeAll
  static void generate() throws IOException {
    Path geoPackage = Files.createDirectory(root.resolve("geopackage"));
    describe(geoPackage, "T", "");
    Data.geoPackage(
        geoPackage.resolve("a.data"),
        "CREATE TABLE T (id INTEGER PRIMARY KEY, c TEXT, a TEXT, b INTEGER, of_ INTEGER, v TEXT,"
            + " e TEXT, f REAL, g BLOB, h TEXT)",
        Data.listed("T"),
        "INSERT INTO gpkg_geometry_columns VALUES ('T', 'g', 7)",
        ("WITH RECURSIVE n(i) AS (SELECT 1 UNION ALL SELECT i + 1 FROM n LIMIT %d) INSERT INTO T"
                + " SELECT i, 'C' || (i %% 20), 'part-' || (i / 1000), i, i %% %d + 1, 'value-' || i,"
                + " 'some text', i / 7.0, %s, NULL FROM n")
            .formatted(OBJECTS, OBJECTS, Data.geometry(7, 1)));
    Path gml = Files.createDirectory(root.resolve("gml"));
    describe(gml, "t:T", "t:");
    try (Writer out = Files.newBufferedWriter(gml.resolve("a.data"), StandardCharsets.UTF_8)) {
      out.write(Data.GML_START);
      for (int i = 1; i <= OBJECTS; i++) {
        out.write(
            ("<c:member><t:T gml:id='i" + i + "'><t:id>" + i + "</t:id><t:c>C" + i % 20)
                + ("</t:c><t:a>part-"
                    + i / 1000
                    + "</t:a><t:b>"
                    + i
                    + "</t:b><t:of_ xlink:href='#i")
                + ((i % OBJECTS + 1) + "'/><t:v>value-" + i + "</t:v><t:e>some text</t:e><t:f>")
                + (i / 7.0
                    + "</t:f><t:g><gml:Point srsName='urn:ogc:def:crs:EPSG::25832'><gml:pos>")
                + "1 2</gml:pos></gml:Point></t:g><t:h nilReason='unknown'/></t:T></c:member>\n");
      }
      out.write("</c:C>");
    }
  }

  private static void describe(Path folder, String source, String prefix) {
    Data.model(
        folder,
        """
        "code": { "type": "string", "enum": ["C1", "C2"] },
        "id": { "type": "string", "x-ogc-role": "id" },
        "linked": { "type": "string" }
        """);
    Data.description(
        folder,
        Data.type(
            "a.data",
            source,
            """
            , "model": "m.json", "properties": {
                "code": { "from": "%1$sc" },
                "id": { "from": ["%1$sa", "%1$sb"], "separator": "/" },
                "linked": { "from": "%1$sv",
                  "linked": { "file": "a.data", "source": "%2$s", "via": "%1$sof_" } } }
            """
                .formatted(prefix, source)));
  }

  @ParameterizedTest
  @ValueSource(strings = {"geopackage", "gml"})
  void isReadWithin60SecondsAnd256MiB(String format) throws Exception {
    long[] times = new long[RUNS];
    for (int run = 0; run < RUNS; run++) {
      Path output = root.resolve(format + run + ".txt");
      Process process =
          new ProcessBuilder(
                  Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                  "-Xmx256m",
                  "-cp",
                  System.getProperty("java.class.path"),
                  SizeRun.class.getName(),
                  root.resolve(format).toString())
              .redirectErrorStream(true)
              .redirectOutput(output.toFile())
              .start();
      int exit = process.waitFor();
      String text = Files.readString(output);
      assertThat(exit).as(text).isZero();
      assertThat(text)
          .contains(
              "objects=100000",
              "elements=10",
              "[code]=Counts[withValue=100000, emptyWithReason=0, empty=0] codes 20",
              "[id]=Counts[withValue=100000, emptyWithReason=0, empty=0]",
              "[linked]=Counts[withValue=100000, emptyWithReason=0, empty=0]");
      times[run] =
          text.lines()
              .filter(l -> l.startsWith("milliseconds="))
              .mapToLong(l -> Long.parseLong(l.substring(l.indexOf('=') + 1)))
              .findFirst()
              .orElseThrow();
    }
    System.out.println(
        "PROJ-5 AC-29 " + format + ": " + Arrays.toString(times) + " ms with 256 MiB of heap");
    Arrays.sort(times);
    assertThat(times[RUNS / 2]).isLessThanOrEqualTo(SECONDS * 1000L);
  }

  @ParameterizedTest
  @ValueSource(strings = {"geopackage", "gml"})
  void stopsWithin5SecondsWhenInterruptedAndClosesItsFile(String format) throws Exception {
    Path folder = root.resolve(format);
    CheckContext context = Data.context(folder);
    for (int wait : new int[] {0, 50, 300}) {
      AtomicReference<Throwable> end = new AtomicReference<>();
      Thread run =
          new Thread(() -> {
            try {
              while (true) {
                DataReader.read(context);
              }
            } catch (InterruptedException e) {
              end.set(e);
            } catch (IOException e) {
              throw new UncheckedIOException(e);
            }
          });
      run.start();
      Thread.sleep(wait);
      long start = System.nanoTime();
      run.interrupt();
      run.join(5000);
      System.out.println(
          "PROJ-5 AC-31 " + format + ": " + (System.nanoTime() - start) / 1_000_000 + " ms");
      assertThat(run.isAlive()).isFalse();
      assertThat(end.get()).isInstanceOf(InterruptedException.class);
      assertThat(SafetyTest.isOpen(folder.resolve("a.data"))).isFalse();
    }
  }
}
