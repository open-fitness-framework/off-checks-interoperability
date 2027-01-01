package org.openfitnessframework.off.checks.interoperability.reference;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.Data;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.JsonString;
import org.openfitnessframework.off.core.json.OffJson;
import org.openfitnessframework.off.core.model.ArtifactRef;
import org.openfitnessframework.off.core.model.AssertionDefinition;
import org.openfitnessframework.off.core.model.ExecutionStatus;
import org.openfitnessframework.off.engine.spi.CheckContext;
import org.openfitnessframework.off.engine.spi.CheckResult;

/** The rules of the check (PROJ-7), on datasets that each show one thing. */
class SpatialReferenceConsistencyCheckTest {

  private static final String EPSG = "http://www.opengis.net/def/crs/EPSG/0/";
  private static final SpatialReferenceConsistencyCheck CHECK =
      new SpatialReferenceConsistencyCheck();

  @TempDir Path dir;
  private Path data = Path.of("");
  private Path output = Path.of("");

  /** What a run gives: the result, and its evidence without spaces. */
  private record Run(CheckResult.Measurement result, String evidence) {

    String value() {
      return result.value() == null ? "none" : result.value().value();
    }

    /** Geometries in the stated system of all geometries. */
    String counts() {
      return detail("geometriesInStatedSystem") + "/" + detail("geometries");
    }

    private String detail(String name) {
      return ((JsonString) Objects.requireNonNull(result.details()).get(name).orElseThrow())
          .value();
    }
  }

  @BeforeEach
  void folders() throws IOException {
    data = Files.createDirectory(dir.resolve("data"));
    output = Files.createDirectory(dir.resolve("output"));
  }

  private Run run() {
    return run(null);
  }

  private Run run(@Nullable String configuration) {
    try (Stream<Path> files = Files.walk(data);
        InputStream definition =
            CHECK.openDefinition(SpatialReferenceConsistencyCheck.DEFINITION)) {
      if (definition == null) {
        throw new AssertionError("no definition");
      }
      CheckResult result =
          CHECK.execute(
              new CheckContext(
                  data,
                  files
                      .filter(Files::isRegularFile)
                      .map(f -> data.relativize(f).toString().replace('\\', '/'))
                      .toList(),
                  new JsonObject(Map.of()),
                  SpatialReferenceConsistencyCheck.DEFINITION,
                  AssertionDefinition.read(definition.readAllBytes()).value(),
                  configuration == null
                      ? null
                      : (JsonObject) OffJson.parse(configuration.getBytes(UTF_8)).value(),
                  output,
                  Instant.EPOCH));
      Path evidence = output.resolve("evidence.json");
      return new Run(
          (CheckResult.Measurement) result,
          Files.exists(evidence) ? Files.readString(evidence).replaceAll("\\s", "") : "");
    } catch (IOException | InterruptedException e) {
      throw new AssertionError(e);
    }
  }

  private static String crs(String code) {
    return "\"crs\": \"" + EPSG + code + "\",";
  }

  private void gml(String members, String... objects) {
    Data.gml(data.resolve("a.gml"), objects);
    Data.description(data, members, Data.type("a.gml", "t:T", ""));
  }

  private static String point(String srsName) {
    return "<gml:Point" + srsName + "><gml:pos>1 2</gml:pos></gml:Point>";
  }

  private static String object(String id, String srsName) {
    return "<t:T gml:id='" + id + "'><t:g>" + point(srsName) + "</t:g></t:T>";
  }

  private static String in(int code) {
    return " srsName='" + EPSG + code + "'";
  }

  private static String place(String object) {
    return "{\"place\":{\"file\":\"a.gml\",\"type\":\"t:T\",\"property\":\"t:g\",\"object\":"
        + object
        + "}}";
  }

  /** AC-1, AC-3, AC-4. */
  @Test
  void theValueIsTheShareAndEveryOtherGeometryIsAGapWithItsPlace() {
    gml(
        crs("25832"),
        object("a", in(25832)),
        object("b", in(4258)),
        object("c", ""),
        object("d", " srsName='secret-system'"),
        object("e", in(25832)),
        "<t:T gml:id='f'><t:g><gml:Point" + in(4258) + "/></t:g></t:T>");

    Run run = run();

    assertThat(run.result().status()).isEqualTo(ExecutionStatus.COMPLETED);
    assertThat(run.result().limitations()).isEmpty();
    assertThat(run.value()).isEqualTo("0.4");
    assertThat(run.counts()).isEqualTo("2/5");
    assertThat(run.evidence())
        .contains("\"counts\":{\"total\":5,\"met\":2,\"notAssessable\":0}")
        .contains(
            "\"code\":\"CRS_DIFFERENT\",\"message\":\"ThedescriptionstatesEPSG25832,"
                + "thegeometryusesEPSG4258.\",\"count\":1,\"occurrences\":["
                + place("\"b\"")
                + "]")
        .contains("\"code\":\"CRS_UNKNOWN\"")
        .contains("\"count\":2,\"occurrences\":[" + place("\"c\"") + "," + place("\"d\"") + "]")
        .doesNotContain("secret");
  }

  @Test
  void theShareIsCutOff() {
    gml(crs("25832"), object("a", in(25832)), object("b", in(25832)), object("c", ""));
    assertThat(run().value()).isEqualTo("0.666666666666");
  }

  /** AC-2. */
  @Test
  void withoutAStatedSystemThereIsOneGapForAllGeometries() {
    gml("", object("a", in(25832)), object("b", ""), object("c", in(4258)));

    Run run = run();

    assertThat(run.value()).isEqualTo("0");
    assertThat(run.counts()).isEqualTo("0/3");
    assertThat(run.evidence())
        .contains("\"total\":3,\"met\":0")
        .contains(
            "\"gaps\":[{\"code\":\"CRS_NOT_STATED\"",
            "\"count\":3,\"occurrences\":[{\"place\":{\"file\":\"dataset-description.json\","
                + "\"pointer\":\"\"}}]}],")
        .contains("\"truncated\":false");
  }

  /** AC-5. */
  @Test
  void notationsOfACodeAreEqualAndCodesWithHeightAreOthers() {
    gml(
        crs("4258"),
        object("a", in(4258)),
        object("b", " srsName='urn:ogc:def:crs:EPSG::4258'"),
        object("c", " srsName='urn:ogc:def:crs:EPSG:8.9:4258'"),
        object("d", in(4937)),
        object("e", " srsName='EPSG:4258'"));

    Run run = run();

    assertThat(run.counts()).isEqualTo("3/5");
    assertThat(run.evidence()).contains("statesEPSG4258,thegeometryusesEPSG4937.");
  }

  /** AC-6. */
  @ParameterizedTest
  @ValueSource(strings = {"", "25832"})
  void withoutAGeometryThereIsNoValue(String code) {
    gml(code.isEmpty() ? "" : crs(code), "<t:T><t:g><gml:Point/></t:g></t:T>", "<t:T/>");

    Run run = run();

    assertThat(run.result().status()).isEqualTo(ExecutionStatus.INAPPLICABLE);
    assertThat(run.value()).isEqualTo("none");
    assertThat(run.result().limitations()).containsExactly("NOTHING_TO_ASSESS");
    assertThat(run.counts()).isEqualTo("0/0");
    assertThat(run.evidence()).contains("\"total\":0", "\"gaps\":[]");
  }

  /** AC-7. */
  @Test
  void invalidInputGivesNoValueAndTheErrors() {
    gml("\"crs\": \"EPSG:25832\",", object("a", in(25832)));
    Run description = run();
    assertThat(description.result().status()).isEqualTo(ExecutionStatus.INCONCLUSIVE);
    assertThat(description.value()).isEqualTo("none");
    assertThat(description.result().limitations()).containsExactly("DESCRIPTION_INVALID");
    assertThat(description.evidence()).contains("\"code\":\"CRS_INVALID\"", "\"pointer\":\"/crs\"");

    gml(crs("25832"), object("a", in(25832)), "<t:T>");
    Run dataset = run();
    assertThat(dataset.result().status()).isEqualTo(ExecutionStatus.INCONCLUSIVE);
    assertThat(dataset.value()).isEqualTo("none");
    assertThat(dataset.result().limitations()).containsExactly("DATASET_UNREADABLE");
    assertThat(dataset.evidence()).contains("\"code\":\"FILE_UNREADABLE\"");
  }

  /** EC-1, with a limit of the evidence. */
  @Test
  void theSameOtherSystemEverywhereIsOneGroup() {
    gml(crs("25832"), object("a", in(4258)), object("b", in(4258)), object("c", in(4258)));

    Run run = run("{\"maxOccurrencesPerGroup\": 2}");

    assertThat(run.value()).isEqualTo("0");
    assertThat(run.evidence())
        .containsOnlyOnce("\"code\":")
        .contains("\"count\":3,", "\"truncated\":true");
  }

  /** EC-2: the same file has two types; the other one has more objects. */
  @Test
  void allGeometriesCountNotObjectTypes() {
    Data.gml(
        data.resolve("a.gml"),
        object("a", in(25832)),
        object("b", in(25832)),
        object("c", in(25832)),
        "<t:U gml:id='d'><t:h>" + point(in(4258)) + "</t:h></t:U>",
        "<t:V gml:id='e'><t:h>" + point(in(4258)) + "</t:h></t:V>");
    Data.description(
        data, crs("25832"), Data.type("a.gml", "t:T", "") + "," + Data.type("a.gml", "t:U", ""));

    Run run = run();

    // t:V is not described: a hint, and no geometry that counts
    assertThat(run.value()).isEqualTo("0.75");
    assertThat(run.counts()).isEqualTo("3/4");
    assertThat(run.evidence()).contains("\"code\":\"OBJECT_TYPE_NOT_DESCRIBED\"");
  }

  /** EC-3: in two properties, and twice in the same one. */
  @Test
  void everyGeometryOfAnObjectCounts() {
    gml(
        crs("25832"),
        "<t:T gml:id='a'><t:g>"
            + point(in(25832))
            + "</t:g><t:g>"
            + point(in(25832))
            + "</t:g><t:g>"
            + point(in(4258))
            + "</t:g><t:g>"
            + point(in(4258))
            + "</t:g><t:h>"
            + point("")
            + "</t:h></t:T>");

    Run run = run();

    assertThat(run.counts()).isEqualTo("2/5");
    assertThat(run.evidence()).contains("\"count\":2,\"occurrences\":[" + place("\"a\""));
  }

  @Test
  void aGeometryOfSeveralPartsIsOneGeometry() {
    String[] parts = {in(25832) + "|" + in(25832), in(25832) + "|" + in(4258), in(25832) + "|"};
    String[] objects = new String[parts.length];
    for (int i = 0; i < parts.length; i++) {
      String[] systems = parts[i].split("\\|", -1);
      objects[i] =
          "<t:T gml:id='m%d'><t:g><gml:MultiPoint><gml:pointMember>%s</gml:pointMember>"
                  .formatted(i, point(systems[0]))
              + "<gml:pointMember>"
              + point(systems[1])
              + "</gml:pointMember></gml:MultiPoint></t:g></t:T>";
    }
    gml(crs("25832"), objects);

    Run run = run();

    assertThat(run.counts()).isEqualTo("1/3");
    assertThat(run.evidence())
        .contains("thegeometryusesEPSG4258.\",\"count\":1,\"occurrences\":[" + place("\"m1\""))
        .contains("\"code\":\"CRS_UNKNOWN\"", "\"occurrences\":[" + place("\"m2\""));
  }

  /** EC-4, and the same rules for a GeoPackage. */
  @Test
  void aGeoPackageGivesTheSystemInTheHeader() {
    Data.geoPackage(
        data.resolve("a.gpkg"),
        "CREATE TABLE T (id INTEGER PRIMARY KEY, other TEXT, G BLOB, H BLOB)",
        Data.listed("T"),
        "INSERT INTO gpkg_geometry_columns VALUES ('T', 'G', 7), ('T', 'H', 7)",
        "INSERT INTO T VALUES (1, 'x', %s, %s), (2, 'x', %s, NULL), (3, 'x', %s, %s)"
            .formatted(
                Data.geometry(7, 1),
                Data.geometry(4258, 1),
                Data.geometry(0, 1),
                Data.geometry(-1, 1),
                Data.geometry(7, 1)));
    Data.description(data, crs("25832"), Data.type("a.gpkg", "T", ""));

    Run run = run();

    String place = "{\"place\":{\"file\":\"a.gpkg\",\"type\":\"T\",\"property\":\"";
    assertThat(run.counts()).isEqualTo("2/5");
    assertThat(run.evidence())
        .contains("usesEPSG4258.\",\"count\":1,\"occurrences\":[" + place + "H\",\"object\":1}}]")
        .contains(
            "\"count\":2,\"occurrences\":["
                + place
                + "G\",\"object\":2}},"
                + place
                + "G\",\"object\":3}}]");
  }

  @ParameterizedTest
  @ValueSource(strings = {"0", "025832", "99999999999999999999999999999999999999999999999999"})
  void aNumberThatIsNoCodeMatchesNothing(String number) {
    gml(crs(number), object("a", in(25832)), object("b", " srsName='" + EPSG + number + "'"));

    Run run = run();

    assertThat(run.value()).isEqualTo("0");
    assertThat(run.evidence())
        .contains("\"code\":\"CRS_DIFFERENT\",\"message\":\"Thenumberinthedescriptionis")
        .contains("\"code\":\"CRS_UNKNOWN\"");
  }

  @Test
  void eachDatasetIsComparedWithItsOwnDescription() throws IOException {
    for (String[] dataset :
        List.of(
            new String[] {"x", crs("25832"), in(25832)},
            new String[] {"y", crs("4258"), in(4258)},
            new String[] {"z", "", in(4258)})) {
      Path folder = Files.createDirectory(data.resolve(dataset[0]));
      Data.gml(folder.resolve("a.gml"), object("a", dataset[2]));
      Data.description(folder, dataset[1], Data.type("a.gml", "t:T", ""));
    }

    Run run = run();

    assertThat(run.counts()).isEqualTo("2/3");
    assertThat(run.evidence()).contains("{\"file\":\"z/dataset-description.json\",");
  }

  @Test
  void anInvalidConfigurationGivesNoValue() {
    gml(crs("25832"), object("a", in(25832)));
    Run run = run("{\"maxGroups\": 0}");
    assertThat(run.result().status()).isEqualTo(ExecutionStatus.ERROR);
    assertThat(run.result().limitations()).containsExactly("CHECK_CONFIGURATION_INVALID");
  }

  @Test
  void onlyItsOwnDefinitionIsOpened() {
    ArtifactRef other =
        new ArtifactRef(
            "https://example.org/other", SpatialReferenceConsistencyCheck.DEFINITION.digest());
    assertThat(CHECK.openDefinition(other)).isNull();
  }
}
