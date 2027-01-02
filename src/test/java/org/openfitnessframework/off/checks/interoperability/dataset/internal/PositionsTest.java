package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Positions of geometries and ends of lines in both formats (PROJ-11 AC-3, AC-6, EC-3 to EC-7). */
class PositionsTest {

  private static final String EPSG = "http://www.opengis.net/def/crs/EPSG/0/";
  private static final String DEGREES = " srsName='" + EPSG + "4258'";
  private static final String LINE = "50 8 50.1 8.1";

  /** Latitude 50, longitude 8 and latitude 50.1, longitude 8.1 in UTM zone 32 by PROJ 9.5.1. */
  private static final double[] ZONE = {
    428333.552496, 5539109.815176, 435633.985470, 5550137.095503
  };

  @TempDir Path dir;

  private static DataResult read(Path folder) {
    try {
      return DataReader.readWithPositions(Data.context(folder));
    } catch (IOException | InterruptedException e) {
      throw new AssertionError(e);
    }
  }

  /** One line for each geometry: fit, and its ends with five decimals or "none". */
  private static List<String> geometries(Path folder) {
    List<String> result = new ArrayList<>();
    if (!(read(folder) instanceof ValidData valid)) {
      throw new AssertionError("the data is not valid");
    }
    try {
      for (DatasetView view : valid.datasets()) {
        view.positions((place, geometry) ->
            result.add(
                geometry.fit()
                    + " "
                    + geometry
                        .ends()
                        .map(e -> text(e.first()) + " " + text(e.last()))
                        .orElse("none")));
      }
    } catch (IOException | InterruptedException e) {
      throw new AssertionError(e);
    }
    return result;
  }

  private static String text(Position position) {
    return String.format(Locale.ROOT, "%.5f,%.5f", position.latitude(), position.longitude())
        .replaceAll("0+(?=,|$)", "")
        .replaceAll("\\.(?=,|$)", "");
  }

  private void gml(String... geometries) {
    String[] objects = new String[geometries.length];
    for (int i = 0; i < objects.length; i++) {
      objects[i] = "<t:T gml:id='o" + i + "'><t:g>" + geometries[i] + "</t:g></t:T>";
    }
    Data.gml(dir.resolve("a.gml"), objects);
    Data.description(dir, Data.type("a.gml", "t:T", ""));
  }

  private void geoPackage(String... geometries) {
    List<String> sql = new ArrayList<>();
    sql.add("CREATE TABLE T (id INTEGER PRIMARY KEY, G BLOB)");
    sql.add(Data.listed("T"));
    sql.add("INSERT INTO gpkg_geometry_columns VALUES ('T', 'G', 7)");
    for (String geometry : geometries) {
      sql.add("INSERT INTO T (G) VALUES (" + geometry + ")");
    }
    Data.geoPackage(dir.resolve("a.gpkg"), sql.toArray(String[]::new));
    Data.description(dir, Data.type("a.gpkg", "T", ""));
  }

  private static String line(String attributes, String positions) {
    return "<gml:LineString" + attributes + ">" + list(positions) + "</gml:LineString>";
  }

  private static String list(String positions) {
    return "<gml:posList>" + positions + "</gml:posList>";
  }

  private static String in(String element, String attributes, String content) {
    return "<gml:%1$s%2$s>%3$s</gml:%1$s>".formatted(element, attributes, content);
  }

  private static String member(String content) {
    return in("curveMember", "", content);
  }

  private static String point(double... numbers) {
    return "01" + Data.little(1) + Data.numbers(numbers);
  }

  @Test
  void gmlFollowsTheOrderOfTheRegister() {
    String eastFirst = "428333.552496 5539109.815176 435633.985470 5550137.095503";
    String northFirst = "5539109.815176 428333.552496 5550137.095503 435633.985470";
    gml(
        line(DEGREES, LINE),
        line(" srsName='urn:ogc:def:crs:EPSG::25832'", eastFirst),
        line(" srsName='" + EPSG + "3044'", northFirst),
        line(DEGREES, "\n 50\t8 \r\n 5.01e1 +8.1 "));
    assertThat(geometries(dir)).hasSize(4).containsOnly("IN_AREA 50,8 50.1,8.1");
  }

  @Test
  void aGeoPackageHasEastFirst() {
    geoPackage(
        Data.geometry(4258, Data.line(8, 50, 8.1, 50.1)),
        Data.geometry(7, Data.line(ZONE)),
        // the system of the register with northing first changes nothing
        Data.geometry(3044, Data.line(ZONE)),
        // an envelope, and big endian in the geometry
        "x'47500003"
            + Data.little(4258)
            + Data.numbers(0, 0, 0, 0)
            + "000000000200000001"
            + "%016X%016X".formatted(Double.doubleToLongBits(8), Double.doubleToLongBits(50))
            + "'");
    Data.change(
        dir.resolve("a.gpkg"),
        "INSERT INTO gpkg_spatial_ref_sys VALUES ('n', 3044, 'EPSG', 3044, '')");
    assertThat(geometries(dir))
        .containsExactly(
            "IN_AREA 50,8 50.1,8.1",
            "IN_AREA 50,8 50.1,8.1",
            "IN_AREA 50,8 50.1,8.1",
            "IN_AREA 50,8 50,8");
  }

  /** EC-7, and the dimension around the coordinates or at a single position. */
  @Test
  void heightsAreIgnored() {
    gml(
        line(DEGREES + " srsDimension='3'", "50 8 100 50.1 8.1 NaN"),
        in("LineString", DEGREES, "<gml:posList srsDimension='3'>50 8 1 50.1 8.1 2</gml:posList>"),
        in("LineString", DEGREES, "<gml:pos>50 8 1</gml:pos><gml:pos>50.1 8.1</gml:pos>"),
        in(
            "LineString",
            DEGREES,
            in("pointProperty", "", "<gml:Point><gml:pos>50 8</gml:pos></gml:Point>")
                + "<gml:pos>50.1 8.1</gml:pos>"));
    assertThat(geometries(dir)).hasSize(4).containsOnly("IN_AREA 50,8 50.1,8.1");

    String z = Data.numbers(8, 50, Double.NaN, 8.1, 50.1, 7);
    String zm = Data.numbers(8, 50, 1, 2, 8.1, 50.1, 1, 2);
    geoPackage(
        Data.geometry(4258, "01" + Data.little(1002) + Data.little(2) + z),
        Data.geometry(4258, "01" + Data.little(2002) + Data.little(2) + z),
        Data.geometry(4258, "01" + Data.little(3002) + Data.little(2) + zm),
        Data.geometry(4258, "01" + Data.little(0x8000_0002) + Data.little(2) + z),
        Data.geometry(
            4258, "01" + Data.little(0xE000_0002) + Data.little(1) + Data.little(2) + zm));
    assertThat(geometries(dir)).hasSize(5).containsOnly("IN_AREA 50,8 50.1,8.1");
  }

  @Test
  void partsThatFollowEachOtherAreOneLine() {
    String a = "50 8 50.1 8.1";
    String b = "50.1 8.1 50.2 8";
    String almost = "50.100000008 8.1 50.2 8";
    String gap = "50.10000002 8.1 50.2 8";
    String line = "IN_AREA 50,8 50.2,8";
    gml(
        in("MultiCurve", DEGREES, member(line("", a)) + member(line("", b))),
        in("MultiCurve", DEGREES, in("curveMembers", "", line("", a) + line("", almost))),
        in("CompositeCurve", DEGREES, member(line("", a)) + member(line("", b))),
        in(
            "Curve",
            DEGREES,
            in(
                "segments",
                "",
                in("LineStringSegment", "", list(a)) + in("Arc", "", list(b + " 50.2 8")))),
        in("MultiCurve", DEGREES, member(line("", a)) + member(line("", gap))),
        in("MultiCurve", DEGREES, member(line("", b)) + member(line("", a))));
    assertThat(geometries(dir))
        .containsExactly(line, line, line, line, "IN_AREA none", "IN_AREA none");

    String first = Data.line(8, 50, 8.1, 50.1);
    String second = Data.line(8.1, 50.1, 8, 50.2);
    geoPackage(
        Data.geometry(4258, Data.parts(5, first, second)),
        Data.geometry(4258, Data.parts(9, first, second)),
        Data.geometry(4258, Data.parts(11, Data.parts(9, first), second)),
        Data.geometry(4258, Data.parts(5, first, Data.line(), second)),
        Data.geometry(4258, Data.parts(5, second, first)));
    assertThat(geometries(dir)).containsExactly(line, line, line, line, "IN_AREA none");
  }

  @Test
  void directionsAndReferencesInGmlAreRespected() {
    String backwards =
        in("OrientableCurve", " orientation='-'", in("baseCurve", "", line("", "50.2 8 50.1 8.1")));
    String reference = "<gml:curveMember xlink:href='#x'/>";
    gml(
        in("CompositeCurve", DEGREES, member(line("", LINE)) + member(backwards)),
        in("OrientableCurve", DEGREES + " orientation='+'", in("baseCurve", "", line("", LINE))),
        in("CompositeCurve", DEGREES, member(line("", LINE)) + reference));
    assertThat(geometries(dir))
        .containsExactly("IN_AREA 50,8 50.2,8", "IN_AREA 50,8 50.1,8.1", "IN_AREA none");
  }

  @Test
  void whatIsNoLineHasNoEnds() {
    String ring = "50 8 50 9 51 9 50 8";
    gml(
        in("Point", DEGREES, "<gml:pos>50 8</gml:pos>"),
        in("Polygon", DEGREES, in("exterior", "", in("LinearRing", "", list(ring)))),
        in(
            "Curve",
            DEGREES,
            in(
                "segments",
                "",
                in(
                    "CircleByCenterPoint",
                    "",
                    "<gml:pos>50 8</gml:pos><gml:radius>3</gml:radius>"))));
    assertThat(geometries(dir)).hasSize(3).containsOnly("IN_AREA none");

    String corners = Data.numbers(8, 50, 9, 50, 9, 51, 8, 50);
    String polygon = "01" + Data.little(3) + Data.little(1) + Data.little(4) + corners;
    geoPackage(
        Data.geometry(4258, point(8, 50)),
        Data.geometry(4258, polygon),
        Data.geometry(4258, Data.parts(4, point(8, 50), point(9, 50))),
        Data.geometry(4258, Data.parts(6, polygon, polygon)),
        Data.geometry(4258, Data.parts(7, polygon, Data.line(8, 50, 9, 50))));
    assertThat(geometries(dir)).hasSize(5).containsOnly("IN_AREA none");
  }

  /** EC-5. */
  @Test
  void aClosedLineAndASinglePositionHaveEqualEnds() {
    gml(line(DEGREES, "50 8"), line(DEGREES, "50 8 50.1 8 50 8"));
    assertThat(geometries(dir)).hasSize(2).containsOnly("IN_AREA 50,8 50,8");
  }

  /** EC-3, and both numbers exchanged. */
  @Test
  void positionsOutsideTheAreaAreRecognised() {
    gml(
        line(DEGREES, "50 8 20 8"),
        line(DEGREES, "8 50 8.1 50.1"),
        line(DEGREES, "8 50 50 8"),
        line(" srsName='" + EPSG + "25832'", "5539109.8 428333.5"));
    assertThat(geometries(dir))
        .containsExactly(
            "OUTSIDE_AREA none", "AXES_SWAPPED none", "OUTSIDE_AREA none", "AXES_SWAPPED none");
  }

  @Test
  void theSystemOfEveryPartCounts() {
    String zone = line(" srsName='" + EPSG + "25832'", "435633.985470 5550137.095503");
    String other = line(" srsName='" + EPSG + "5514'", "1 2");
    gml(
        in("MultiCurve", "", member(line(DEGREES, LINE)) + member(zone)),
        in("MultiCurve", "", member(line(DEGREES, LINE)) + member(other)),
        in("MultiCurve", "", member(line(DEGREES, LINE)) + member(line("", "1 2"))));
    assertThat(geometries(dir))
        .containsExactly(
            "IN_AREA 50,8 50.1,8.1", "SYSTEM_NOT_SUPPORTED none", "SYSTEM_UNKNOWN none");
  }

  @Test
  void otherFormsAreNotReadable() {
    gml(
        in("LineString", DEGREES, "<gml:coordinates>50,8 50.1,8.1</gml:coordinates>"),
        in("Grid", DEGREES, "<gml:axisLabels>x y</gml:axisLabels>"));
    assertThat(geometries(dir)).hasSize(2).containsOnly("NOT_READABLE none");

    geoPackage(
        // the flag for extended geometries
        "x'47500021" + Data.little(4258) + "00'",
        Data.geometry(4258, "01" + Data.little(99)),
        Data.geometry(4258, Data.line()));
    assertThat(geometries(dir)).hasSize(3).containsOnly("NOT_READABLE none");
  }

  /** EC-4: text that is no finite number, and positions that are not complete. */
  @ParameterizedTest
  @ValueSource(
      strings = {
        "50 NaN",
        "INF 8",
        "50 1e999",
        "50 x",
        "50,8",
        "50 8d",
        "0x1p3 8",
        "50 8 51",
        "50",
        "- 8"
      })
  void aDamagedPositionInGmlStopsReading(String positions) {
    gml(line(DEGREES, LINE), line(DEGREES, positions));
    assertDamaged("a.gml", true);
    // the checks that need no positions read the file as before (AC-2)
    assertThat(Data.errors(dir)).isEmpty();
  }

  @ParameterizedTest
  @CsvSource({"srsDimension='x'", "srsDimension='1'", "srsDimension='3'"})
  void aWrongDimensionStopsReading(String dimension) {
    gml(line(DEGREES + " " + dimension, LINE));
    assertDamaged("a.gml", true);
  }

  /** A number longer than any real one is not collected to its end. */
  @Test
  void anEndlessNumberStopsReading() {
    gml(line(DEGREES, "50 8." + "0".repeat(998)));
    assertThat(geometries(dir)).singleElement().asString().startsWith("IN_AREA");
    gml(line(DEGREES, "50 8." + "0".repeat(999)));
    assertDamaged("a.gml", true);
  }

  @Test
  void aDamagedPositionInAGeoPackageStopsReading() {
    List<String> damaged =
        List.of(
            Data.line(Double.NaN, 50),
            Data.line(8, Double.POSITIVE_INFINITY),
            "01" + Data.little(2) + Data.little(2) + Data.numbers(8, 50),
            "01" + Data.little(2) + Data.little(-1) + Data.numbers(8, 50),
            "07" + Data.little(1) + Data.numbers(8, 50),
            "01",
            "",
            ("01" + Data.little(7) + Data.little(1)).repeat(200) + point(8, 50));
    for (String wkb : damaged) {
      geoPackage(Data.geometry(4258, point(8, 50)), Data.geometry(4258, wkb));
      assertDamaged("a.gpkg", false);
      assertThat(Data.errors(dir)).isEmpty();
      // in a system that is not supported, nobody knows what the numbers mean
      Data.change(
          dir.resolve("a.gpkg"),
          "UPDATE gpkg_spatial_ref_sys SET organization_coordsys_id = 5514 WHERE srs_id = 4258");
      assertThat(geometries(dir)).hasSize(2).containsOnly("SYSTEM_NOT_SUPPORTED none");
      try {
        Files.delete(dir.resolve("a.gpkg"));
      } catch (IOException e) {
        throw new AssertionError(e);
      }
    }
  }

  private void assertDamaged(String file, boolean hasLine) {
    assertThat(read(dir)).isInstanceOf(InvalidData.class);
    InvalidData invalid = (InvalidData) read(dir);
    assertThat(invalid.limitation()).isEqualTo("DATASET_UNREADABLE");
    assertThat(invalid.errors())
        .singleElement()
        .satisfies(e -> {
          assertThat(e.code()).isEqualTo(DataErrorCode.FILE_UNREADABLE.name());
          assertThat(e.file()).isEqualTo(file);
          assertThat(e.finding().message()).contains("finite numbers");
          assertThat(e.line().isPresent()).isEqualTo(hasLine);
        });
  }

  @Test
  void hostileGeometriesMeetALimit() {
    geoPackage("zeroblob(" + (GeoPackageFile.MAX_GEOMETRY + 1) + ")");
    assertLimit("16 MiB");
    String point = "<gml:Point><gml:pos/></gml:Point>";
    gml(in("Point", "", "<gml:pos>1 2</gml:pos>") + point.repeat(GmlFile.MAX_GEOMETRIES));
    assertLimit("100,000 geometries");
  }

  private void assertLimit(String text) {
    assertThat(read(dir)).isInstanceOf(InvalidData.class);
    assertThat(((InvalidData) read(dir)).errors())
        .singleElement()
        .satisfies(e -> {
          assertThat(e.code()).isEqualTo(DataErrorCode.LIMIT_EXCEEDED.name());
          assertThat(e.finding().message()).contains(text);
        });
  }
}
