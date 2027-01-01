package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import static java.nio.charset.StandardCharsets.ISO_8859_1;
import static java.nio.charset.StandardCharsets.UTF_16;
import static java.nio.charset.StandardCharsets.UTF_16LE;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceLimits;
import org.openfitnessframework.off.engine.spi.CheckContext;

/** Files of strangers: formats, damage, nothing external, no values in messages. */
class SafetyTest {

  private static final String GML = "xmlns:gml='http://www.opengis.net/gml/3.2'";

  @TempDir Path dir;

  private void describe(String file, String source) {
    Data.description(dir, Data.type(file, source, ""));
  }

  private DataError onlyError() {
    List<DataError> errors = Data.errors(dir);
    assertThat(errors).hasSize(1);
    return errors.getFirst();
  }

  private String code(byte[] content) {
    describe("a.data", "t:T");
    Data.write(dir.resolve("a.data"), content);
    return Data.read(dir) instanceof InvalidData invalid
        ? invalid.errors().getFirst().code()
        : "read";
  }

  private String code(String content) {
    return code(content.getBytes(UTF_8));
  }

  @Test
  void theFormatIsRecognisedFromTheContent() throws Exception {
    Data.geoPackage(dir.resolve("a.gml"), "CREATE TABLE T (a)", Data.listed("T"));
    describe("a.gml", "T");
    assertThat(Data.view(dir).objectTypes().getFirst().objects()).isZero();

    byte[] bytes = Files.readAllBytes(dir.resolve("a.gml"));
    Files.delete(dir.resolve("a.gml"));
    Arrays.fill(bytes, 68, 72, (byte) 0);
    assertThat(code(bytes)).isEqualTo("FORMAT_NOT_SUPPORTED");
    assertThat(code(Arrays.copyOf(bytes, 50))).isEqualTo("FILE_UNREADABLE");
    assertThat(code("")).isEqualTo("FORMAT_NOT_SUPPORTED");
    assertThat(code("{}")).isEqualTo("FORMAT_NOT_SUPPORTED");
    assertThat(code("<a/>")).isEqualTo("FORMAT_NOT_SUPPORTED");
    assertThat(code("<a xmlns:gml='http://www.opengis.net/gml'/>"))
        .isEqualTo("FORMAT_NOT_SUPPORTED");
    assertThat(code("\n<a " + GML + "/>")).isEqualTo("read");
    assertThat(code("<gml:a " + GML + ">")).isEqualTo("FILE_UNREADABLE");
    assertThat(((InvalidData) Data.read(dir)).limitation()).isEqualTo("DATASET_UNREADABLE");
  }

  @Test
  void onlyFilesThatTheDescriptionNamesAreOpened() {
    Data.gml(dir.resolve("a.gml"), "<t:T/>");
    Data.write(dir.resolve("b.gml"), "<not well-formed");
    Data.model(dir, "\"a\": { \"type\": \"string\" }");
    Data.description(dir, Data.type("a.gml", "t:T", ", \"model\": \"m.json\""));
    assertThat(Data.view(dir).hints())
        .extracting(Hint::code, Hint::file)
        .containsExactly(tuple(Hint.Code.FILE_NOT_DESCRIBED, "b.gml"));
  }

  @Test
  void aGeoPackageThatIsCutOffOrDamagedCannotBeRead() throws Exception {
    Path file = dir.resolve("a.gpkg");
    Data.geoPackage(
        file,
        "CREATE TABLE T (a TEXT)",
        Data.listed("T"),
        "WITH RECURSIVE n(i) AS (SELECT 1 UNION ALL SELECT i + 1 FROM n WHERE i < 5000)"
            + " INSERT INTO T SELECT printf('%0100d', i) FROM n");
    describe("a.gpkg", "T");
    assertThat(Data.view(dir).objectTypes().getFirst().objects()).isEqualTo(5000);
    byte[] bytes = Files.readAllBytes(file);

    Files.write(file, Arrays.copyOf(bytes, bytes.length - 4096));
    assertThat(onlyError().code()).isEqualTo("FILE_UNREADABLE");

    byte[] damaged = bytes.clone();
    Arrays.fill(damaged, bytes.length - 40_960, bytes.length - 36_864, (byte) 0);
    Files.write(file, damaged);
    assertThat(onlyError().code()).isEqualTo("FILE_UNREADABLE");

    Arrays.fill(damaged, 100, 4096, (byte) 1);
    Files.write(file, damaged);
    assertThat(onlyError().file()).isEqualTo("a.gpkg");
  }

  @Test
  void aGeoPackageNeedsATableOfContents() {
    Data.geoPackage(
        dir.resolve("a.gpkg"),
        "CREATE TABLE T (a)",
        "DROP TABLE gpkg_contents",
        "CREATE VIEW gpkg_contents AS SELECT 'T' AS table_name, 'features' AS data_type");
    describe("a.gpkg", "T");
    assertThat(onlyError().code()).isEqualTo("FILE_UNREADABLE");
  }

  @Test
  void sqliteCanOnlyRead() throws Exception {
    Path file = dir.resolve("a ü%20?.gpkg");
    Path plain = dir.resolve("plain.gpkg");
    Data.geoPackage(plain, "CREATE TABLE T (a)");
    Files.move(plain, file);
    byte[] before = Files.readAllBytes(file);
    try (Connection connection = GeoPackageFile.connect(file);
        Statement statement = connection.createStatement()) {
      for (String sql :
          List.of(
              "INSERT INTO T VALUES (1)",
              "DELETE FROM T",
              "ATTACH ':memory:' AS other",
              "SELECT load_extension('other')")) {
        assertThatThrownBy(() -> statement.execute(sql)).isInstanceOf(SQLException.class);
      }
      try (var rows = statement.executeQuery("PRAGMA trusted_schema")) {
        assertThat(rows.getInt(1)).isZero();
      }
    }
    assertThat(Files.readAllBytes(file)).isEqualTo(before);
    try (Stream<Path> files = Files.list(dir)) {
      assertThat(files).containsExactly(file);
    }
  }

  @Test
  void brokenXmlHasAPosition() {
    Data.write(dir.resolve("a.gml"), Data.GML_START + "\n<c:member>\n  <t:T></t:U>");
    describe("a.gml", "t:T");
    DataError error = onlyError();
    assertThat(error.code()).isEqualTo("FILE_UNREADABLE");
    assertThat(error.line()).hasValue(3);
    assertThat(error.column().getAsInt()).isPositive();
    assertThat(error.toString()).startsWith("FILE_UNREADABLE a.gml:3 ");

    Data.write(
        dir.resolve("a.gml"), Data.GML_START + "<c:member><t:T>&unknown;</t:T></c:member></c:C>");
    assertThat(onlyError().code()).isEqualTo("FILE_UNREADABLE");
  }

  @Test
  void encodingsAreReadAlikeAndMustFit() {
    String text =
        "<?xml version='1.0' encoding='%s'?>\n"
            + Data.GML_START
            + "<c:member><t:T><t:c>Straße</t:c></t:T></c:member></c:C>";
    Data.description(
        dir,
        Data.type(
            "a.gml",
            "t:T",
            ", \"additions\": { \"t:c\": { \"type\": \"string\", \"enum\": [] } }"));
    Path file = dir.resolve("a.gml");
    Data.write(file, text.formatted("UTF-8"), UTF_8);
    DatasetView expected = Data.view(dir);
    assertThat(expected.objectTypes().getFirst().values().getFirst().codes())
        .extracting(CodeCount::code)
        .containsExactly("Straße");
    Data.write(file, text.formatted("UTF-16"), UTF_16);
    assertThat(Data.view(dir)).isEqualTo(expected);
    Data.write(file, text.formatted("ISO-8859-1"), ISO_8859_1);
    assertThat(Data.view(dir)).isEqualTo(expected);

    Data.write(file, text.formatted("UTF-8"), ISO_8859_1);
    assertThat(onlyError()).extracting(DataError::code).isEqualTo("FILE_UNREADABLE");
    assertThat(onlyError().line()).hasValue(2);
    Data.write(file, text.formatted("UTF-8"), UTF_16LE);
    assertThat(onlyError().code()).isEqualTo("FILE_UNREADABLE");
  }

  @Test
  void nothingOutsideTheFileIsOpened() throws Exception {
    AtomicInteger requests = new AtomicInteger();
    HttpServer server =
        HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    server.createContext(
        "/",
        exchange -> {
          requests.incrementAndGet();
          exchange.sendResponseHeaders(404, -1);
          exchange.close();
        });
    server.start();
    try {
      String address = "http://127.0.0.1:" + server.getAddress().getPort() + "/x";
      describe("a.gml", "t:T");
      Data.gml(
          dir.resolve("a.gml"),
          ("<t:T xsi:schemaLocation='urn:t %1$s' xsi:noNamespaceSchemaLocation='%1$s'>"
                  + "<t:a xlink:href='%1$s'/><xi:include xmlns:xi='http://www.w3.org/2001/XInclude'"
                  + " href='%1$s'/><t:g><gml:Point srsName='%1$s'><gml:pos>1 2</gml:pos>"
                  + "</gml:Point></t:g></t:T>")
              .formatted(address));
      assertThat(Data.view(dir).objectTypes().getFirst().elements()).hasSize(3);

      for (String doctype :
          List.of(
              "<!DOCTYPE c SYSTEM '" + address + "'>",
              "<!DOCTYPE c [<!ENTITY e SYSTEM '" + address + "'>]>",
              "<!DOCTYPE c [<!ENTITY e 'expanded'>]>")) {
        Data.write(
            dir.resolve("a.gml"),
            doctype + Data.GML_START + "<c:member><t:T>&e;</t:T></c:member></c:C>");
        DataError error = onlyError();
        assertThat(error.code()).isEqualTo("FILE_UNREADABLE");
        assertThat(error.message()).contains("document type declaration");
      }
      assertThat(requests).hasValue(0);
    } finally {
      server.stop(0);
    }
  }

  @Test
  void errorsOfAllFilesAreReportedAtOnceUpToAHundred() throws Exception {
    Data.geoPackage(dir.resolve("a.gpkg"), "CREATE TABLE T (a)", Data.listed("T"));
    Data.write(dir.resolve("b.gml"), "<c");
    StringBuilder additions = new StringBuilder();
    for (int i = 0; i < 120; i++) {
      additions
          .append(i == 0 ? "" : ",")
          .append("\"x")
          .append(i)
          .append("\": {\"type\":\"string\"}");
    }
    Data.description(
        dir,
        Data.type("b.gml", "t:T", "")
            + ","
            + Data.type("a.gpkg", "T", ", \"additions\": {" + additions + "}"));

    InvalidData invalid = (InvalidData) Data.read(dir);

    assertThat(invalid.more()).isTrue();
    assertThat(invalid.errors()).hasSize(100);
    assertThat(invalid.errors().getFirst().file()).isEqualTo("b.gml");
    assertThat(invalid.errors().get(99).pointer()).hasValue("/objectTypes/1/additions/x98");
    assertThat(invalid.limitation()).isEqualTo("DATASET_UNREADABLE");

    CheckContext context = Data.context(dir);
    var result = invalid.result(context, new EvidenceLimits(100, 100));
    assertThat(result.limitations()).containsExactly("DATASET_UNREADABLE");
    assertThat(Files.readString(dir.resolve("evidence.json")))
        .contains("FILE_UNREADABLE", "COLUMN_NOT_FOUND", "MORE_ERRORS");
  }

  @Test
  void anInvalidDescriptionComesBeforeTheData() {
    Data.description(dir, "{}");
    InvalidData invalid = (InvalidData) Data.read(dir);
    assertThat(invalid.limitation()).isEqualTo("DESCRIPTION_INVALID");
    assertThat(invalid.errors())
        .allMatch(DataError::inDescription)
        .extracting(DataError::code)
        .containsExactly("MEMBER_MISSING", "MEMBER_MISSING");
  }

  @Test
  void noErrorOrHintHoldsAValue() {
    String marker = "zz-marker";
    Data.geoPackage(
        dir.resolve("a.gpkg"),
        "CREATE TABLE T (k TEXT, c TEXT)",
        "CREATE TABLE V (t TEXT, c TEXT)",
        "CREATE TABLE other (a TEXT)",
        Data.listed("T"),
        Data.listed("V"),
        Data.listed("other"),
        "INSERT INTO T VALUES ('zz-marker', 'zz-marker')",
        "INSERT INTO other VALUES ('zz-marker')",
        "INSERT INTO V VALUES ('1', 'zz-marker1'), ('1', 'zz-marker2')");
    Data.model(dir, "\"c\": { \"type\": \"string\", \"enum\": [\"A\"] }");
    String types =
        Data.type(
            "a.gpkg",
            "T",
            ", \"model\": \"m.json\", \"properties\": { \"c\": { \"from\": \"c\", \"linked\":"
                + " { \"file\": \"a.gpkg\", \"source\": \"V\", \"via\": \"t\" } } }");
    Data.description(dir, types);
    assertThat(Data.view(dir).hints())
        .hasSize(2)
        .allSatisfy(h -> assertThat(h + h.finding().message()).doesNotContain(marker));

    for (String content :
        List.of(
            "<t:T><t:a>zz-marker</t:b></t:T>",
            "<t:T zz:a='zz-marker'/>",
            "<t:T>&zz-marker;</t:T>",
            "<t:Other>zz-marker</t:Other>")) {
      Data.gml(dir.resolve("b.gml"), content);
      Data.description(dir, types + "," + Data.type("b.gml", "t:T", ""));
      DataError error = onlyError();
      assertThat(error.toString() + error.finding().message()).doesNotContain(marker);
    }
  }

  @Test
  void dataThatHasChangedGivesNoIdentifiers() {
    Data.description(
        dir,
        Data.type(
            "a.gml",
            "t:T",
            ", \"additions\": { \"t:a\": { \"type\": \"string\", \"x-ogc-role\": \"id\" } }"));
    Data.gml(dir.resolve("a.gml"), "<t:T><t:a>1</t:a></t:T>");
    DatasetView view = Data.view(dir);
    Data.write(dir.resolve("a.gml"), "<c");
    ObjectTypeView type = view.objectTypes().getFirst();
    assertThatThrownBy(
            () -> view.identifiers(type, type.values().getFirst(), (o, presence, values) -> {}))
        .isInstanceOf(IOException.class);
  }

  /** Whether this process has a file open; only Linux can tell. */
  static boolean isOpen(Path file) throws IOException {
    Path open = Path.of("/proc/self/fd");
    if (!Files.isDirectory(open)) {
      return false;
    }
    try (Stream<Path> handles = Files.list(open)) {
      return handles.anyMatch(h -> {
        try {
          return Objects.equals(Files.readSymbolicLink(h), file.toRealPath());
        } catch (IOException e) {
          return false;
        }
      });
    }
  }
}
