package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Part;

/** Lines with the names of what they connect (PROJ-12 AC-5, AC-7). */
class LinesTest {

  private static final String MODEL =
      """
      "line": { "format": "geometry-linestring" },
      "from": { "type": "string", "x-ogc-role": "reference" },
      "to": { "type": "string", "x-ogc-role": "reference", "x-ogc-nullValues": ["-1"] }
      """;
  private static final LineRequest REQUEST =
      new LineRequest(
          "https://example.org/m", List.of("line"), List.of(List.of("from"), List.of("to")));

  @TempDir Path dir;

  /** One line for each object: type, address, number of ends, names. */
  private List<String> lines() throws Exception {
    List<String> result = new ArrayList<>();
    DataResult read = DataReader.readWithPositions(Data.context(dir));
    assertThat(read).isInstanceOf(ValidData.class);
    if (read instanceof ValidData valid) {
      valid
          .datasets()
          .getFirst()
          .lines(
              REQUEST,
              (type, object, geometries, names) ->
                  result.add(
                      type
                          + " "
                          + ((Part) object).text()
                          + " "
                          + geometries.stream().filter(g -> g.ends().isPresent()).count()
                          + " "
                          + names));
    }
    return result;
  }

  private static String properties(String text) {
    return ", \"model\": \"m.json\", \"properties\": { " + text + " }";
  }

  @Test
  void keysOfAGeoPackageAreComparedAsKeys() throws Exception {
    Data.model(dir, MODEL);
    Data.geoPackage(
        dir.resolve("a.gpkg"),
        "CREATE TABLE L (id INTEGER PRIMARY KEY, a REAL, b, G BLOB)",
        "CREATE TABLE N (id INTEGER PRIMARY KEY)",
        Data.listed("L"),
        Data.listed("N"),
        "INSERT INTO gpkg_geometry_columns VALUES ('L', 'G', 7)",
        "INSERT INTO L VALUES (1, 7.0, ' x ', "
            + Data.geometry(7, Data.line(428333, 5539109, 428334, 5539109))
            + "), (2, 7, -1, NULL), (3, NULL, '', NULL)");
    String line =
        Data.type(
            "a.gpkg",
            "L",
            properties(
                "\"line\": { \"from\": \"G\" }, \"from\": { \"from\": \"a\" },"
                    + " \"to\": { \"from\": \"b\" }"));
    // a table without the model is not read
    Data.description(dir, Data.type("a.gpkg", "N", "") + ", " + line);
    assertThat(lines()).containsExactly("1 1 1 [7, x]", "1 2 0 [7]", "1 3 0 []");
  }

  /** The references are on objects of their own, and the line is on another one too. */
  @Test
  void namesAreAlsoFoundThroughLinks() throws Exception {
    Data.model(dir, MODEL);
    String link = ", \"linked\": { \"file\": \"a.gml\", \"source\": \"t:E\", \"via\": \"t:of\" } }";
    Data.description(
        dir,
        Data.type(
            "a.gml",
            "t:L",
            properties(
                "\"line\": { \"from\": \"t:g\""
                    + link
                    + ", \"from\": { \"from\": \"t:start\""
                    + link
                    + ", \"to\": { \"from\": \"t:end/@xlink:href\" }")));
    Data.gml(
        dir.resolve("a.gml"),
        "<t:L gml:id='l1'><t:end xlink:href='other.gml#n2'/></t:L>",
        "<t:L gml:id='l2'><t:end xlink:href='https://example.org/?id=n3'/></t:L>",
        "<t:E gml:id='e1'><t:of xlink:href='#l1'/><t:start xlink:href='x.gml#n1'/><t:g/></t:E>");
    assertThat(lines()).containsExactly("0 l1 0 [n1, n2]", "0 l2 0 [n3]");
  }
}
