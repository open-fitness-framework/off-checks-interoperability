package org.openfitnessframework.off.checks.interoperability.reference;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.Data;
import org.openfitnessframework.off.checks.interoperability.example.TwoCountries;
import org.openfitnessframework.off.checks.interoperability.identifier.Measured;
import org.openfitnessframework.off.core.model.ExecutionStatus;

/** The rules of the check (PROJ-11 AC-1, AC-7 to AC-11, EC-2 to EC-7). */
class CommonReferenceSystemCheckTest {

  private static final String EPSG = " srsName='http://www.opengis.net/def/crs/EPSG/0/";
  private static final CommonReferenceSystemCheck CHECK = new CommonReferenceSystemCheck();

  @TempDir Path dir;

  private static String object(String id, String system, String position) {
    return "<t:T gml:id='%s'><t:g><gml:Point%s><gml:pos>%s</gml:pos></gml:Point></t:g></t:T>"
        .formatted(id, system.isEmpty() ? "" : EPSG + system + "'", position);
  }

  private static void gml(Path folder, String... objects) {
    Data.gml(folder.resolve("a.gml"), objects);
    Data.description(folder, Data.type("a.gml", "t:T", ""));
  }

  private static Map<String, String> details(int all, int met) {
    return Map.of(
        "geometries", Integer.toString(all), "geometriesInCommonSystem", Integer.toString(met));
  }

  @Test
  void everyGeometryThatDoesNotCountIsAGapWithItsPlace() {
    gml(
        dir,
        object("a", "4258", "50.123 8.456"),
        object("b", "5514", "-598000 -1160000"),
        object("c", "", "50 8"),
        object("d", "4258", "20 8"),
        object("e", "4258", "8.456 50.123"),
        object("f", "4258' srsDimension='3", "50 8 200"),
        "<t:T gml:id='g'><t:g><gml:Point" + EPSG + "4258'/></t:g></t:T>",
        "<t:T gml:id='h'><t:g><gml:LineString"
            + EPSG
            + "4258'><gml:coordinates>50,8</gml:coordinates></gml:LineString></t:g></t:T>");

    Measured result = Measured.of(CHECK, dir);

    assertThat(result.status()).isEqualTo(ExecutionStatus.COMPLETED);
    assertThat(result.details()).isEqualTo(details(7, 2));
    assertThat(result.value()).isEqualTo("0.285714285714");
    assertThat(result.counts()).isEqualTo("7/2/1");
    assertThat(result.gaps())
        .containsExactly(
            "SYSTEM_NOT_SUPPORTED a.gml t:T t:g b",
            "SYSTEM_UNKNOWN a.gml t:T t:g c",
            "OUTSIDE_AREA a.gml t:T t:g d",
            "AXES_SWAPPED a.gml t:T t:g e");
    assertThat(result.evidence())
        .contains("uses EPSG 5514,")
        .doesNotContain("598000", "50.123", "8.456");
  }

  /** AC-1: two folders, two formats, two systems. */
  @Test
  void everyEntryNamesTheFolderOfItsDataset() throws Exception {
    Path one = Files.createDirectory(dir.resolve("one"));
    Path two = Files.createDirectory(dir.resolve("two"));
    gml(one, object("a", "4258", "50 8"), object("b", "4258", "0 0"));
    Data.geoPackage(
        two.resolve("b.gpkg"),
        "CREATE TABLE T (id INTEGER PRIMARY KEY, G BLOB)",
        Data.listed("T"),
        "INSERT INTO gpkg_geometry_columns VALUES ('T', 'G', 7)",
        "INSERT INTO T VALUES (1, %s), (2, %s)"
            .formatted(
                Data.geometry(7, Data.line(428333, 5539109, 428334, 5539109)),
                Data.geometry(7, Data.line(0, 0))));
    Data.description(two, Data.type("b.gpkg", "T", ""));
    Files.writeString(two.resolve("more.txt"), "x");

    Measured result = Measured.of(CHECK, dir);

    assertThat(result.value()).isEqualTo("0.5");
    assertThat(result.gaps())
        .containsExactly("OUTSIDE_AREA one/a.gml t:T t:g b", "OUTSIDE_AREA two/b.gpkg T G 2");
    assertThat(result.hints()).containsExactly("FILE_NOT_DESCRIBED two/more.txt");

    // EC-2: one description is not valid
    Data.write(two.resolve("dataset-description.json"), "{}");
    Measured invalid = Measured.of(CHECK, dir);
    assertThat(invalid.status()).isEqualTo(ExecutionStatus.INCONCLUSIVE);
    assertThat(invalid.value()).isNull();
    assertThat(invalid.limitations()).containsExactly("DESCRIPTION_INVALID");
    assertThat(invalid.evidence()).contains("\"two/dataset-description.json\"");
  }

  /** AC-10. */
  @ParameterizedTest
  @ValueSource(strings = {"1", "2"})
  void theExampleCountriesHaveACommonSystem(String version) {
    assertThat(Measured.of(CHECK, TwoCountries.published("auria", version)).value()).isEqualTo("1");
    assertThat(Measured.of(CHECK, TwoCountries.published("borea", version)).value()).isEqualTo("1");
    Measured both = Measured.of(CHECK, TwoCountries.together(dir, version));
    assertThat(both.value()).isEqualTo("1");
    assertThat(both.gaps()).isEmpty();
  }

  /** AC-11. */
  @Test
  void exchangedAxesOfAuriaAreNamed() throws Exception {
    Path auria = TwoCountries.copy("auria", "1", dir.resolve("auria"));
    Path file = auria.resolve("auria-roads.gml");
    String text = Files.readString(file);
    Files.writeString(
        file, Pattern.compile("(\\d+\\.\\d{7}) (\\d+\\.\\d{7})").matcher(text).replaceAll("$2 $1"));

    Measured result = Measured.of(CHECK, auria);

    assertThat(result.value()).isEqualTo("0");
    int all = Integer.parseInt(Objects.requireNonNull(result.details().get("geometries")));
    assertThat(all).isGreaterThan(500);
    assertThat(result.counts()).isEqualTo(all + "/0/0");
    // one group; the hints after the gaps are about the description of Auria
    assertThat(result.evidence().substring(0, result.evidence().indexOf("\"hints\":")))
        .containsOnlyOnce("\"code\":")
        .contains("\"code\": \"AXES_SWAPPED\"", "\"count\": " + all);
  }

  /** EC-4 and EC-6. */
  @Test
  void withoutUsableInputThereIsNoValue() {
    gml(dir, object("a", "4258", "50 NaN"));
    Measured damaged = Measured.of(CHECK, dir);
    assertThat(damaged.status()).isEqualTo(ExecutionStatus.INCONCLUSIVE);
    assertThat(damaged.limitations()).containsExactly("DATASET_UNREADABLE");
    assertThat(damaged.value()).isNull();

    gml(dir, "<t:T gml:id='a'/>");
    Measured nothing = Measured.of(CHECK, dir);
    assertThat(nothing.status()).isEqualTo(ExecutionStatus.INAPPLICABLE);
    assertThat(nothing.limitations()).containsExactly("NOTHING_TO_ASSESS");
    assertThat(nothing.value()).isNull();
    assertThat(nothing.details()).isEqualTo(details(0, 0));
    assertThat(nothing.counts()).isEqualTo("0/0/0");
  }

  @Test
  void theDefinitionNamesNoDataModel() throws Exception {
    try (var document =
        Objects.requireNonNull(CHECK.openDefinition(CHECK.definitions().iterator().next()))) {
      assertThat(new String(document.readAllBytes(), UTF_8))
          .doesNotContainPattern("(?i)inspire|road|transport|auria|borea")
          .contains("COUNTED:", "WHAT IS MET:", "NOT SAID:", "NOTHING_TO_ASSESS");
    }
  }
}
