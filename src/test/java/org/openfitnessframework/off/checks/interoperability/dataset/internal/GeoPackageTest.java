package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** What the view has for a GeoPackage. */
class GeoPackageTest {

  @TempDir Path dir;

  private Path file() {
    return dir.resolve("a.gpkg");
  }

  private void describe(String more) {
    Data.description(dir, Data.type("a.gpkg", "T", more));
  }

  private ObjectTypeView type() {
    return Data.view(dir).objectTypes().getFirst();
  }

  @Test
  void everyColumnIsAnElementAndItsObjectsAddUp() {
    Data.geoPackage(
        file(),
        "CREATE TABLE T (fid INTEGER PRIMARY KEY, \"a/b ü\" TEXT, n REAL, pic BLOB, none TEXT)",
        Data.listed("T"),
        "INSERT INTO T VALUES (3, 'x', 0.0, x'01', NULL), (4, '', NULL, x'', NULL),"
            + " (9, ' \t\n', 1, NULL, NULL)");
    describe(", \"additions\": { \"a/b ü\": { \"type\": \"string\" } }");

    ObjectTypeView type = type();

    assertThat(type.objects()).isEqualTo(3);
    assertThat(type.elements())
        .extracting(ElementView::name, ElementView::described, ElementView::counts)
        .containsExactly(
            tuple("a/b ü", true, new Counts(1, 0, 2)),
            tuple("fid", false, new Counts(3, 0, 0)),
            tuple("n", false, new Counts(2, 0, 1)),
            tuple("pic", false, new Counts(1, 0, 2)),
            tuple("none", false, new Counts(0, 0, 3)));
    assertThat(type.elements()).allMatch(e -> e.counts().objects() == 3 && e.nested().isEmpty());
  }

  @Test
  void anEmptyTableIsValid() {
    Data.geoPackage(file(), "CREATE TABLE T (fid INTEGER PRIMARY KEY)", Data.listed("T"));
    describe("");
    assertThat(type().objects()).isZero();
    assertThat(type().elements()).extracting(ElementView::counts).containsOnly(new Counts(0, 0, 0));
  }

  @Test
  void codesAreCountedWithFirstObjectAndTarget() {
    Data.model(
        dir,
        """
        "a": { "type": "integer", "oneOf": [ { "const": 1, "title": "One" }, { "const": 2 } ],
               "x-ogc-nullValues": [99, 1] },
        "b": { "type": "string", "x-ogc-codelistUri": "https://example.org/v" }
        """);
    Data.geoPackage(
        file(),
        "CREATE TABLE T (i INTEGER, r REAL, s TEXT)",
        Data.listed("T"),
        "INSERT INTO T VALUES (2.0, 1, ' X '), (2, 2, 'https://example.org/v/q'), (1, 99, 'X'),"
            + " (99, 3, '')");
    describe(
        """
        , "model": "m.json", "properties": { "a": { "from": "i" },
            "b": { "from": "s", "codes": { "X": "" } } },
          "additions": { "r": { "type": "number", "enum": [1, 2] } }
        """);

    ObjectTypeView type = type();

    // 1 is explained by the model and stands for nothing, 99 is not explained
    assertThat(Data.value(type, "a").counts()).isEqualTo(new Counts(2, 1, 1));
    assertThat(Data.element(type, "i").counts()).isEqualTo(new Counts(2, 1, 1));
    assertThat(Data.value(type, "a").codes())
        .extracting(CodeCount::code, CodeCount::objects, c -> c.first().text(), CodeCount::target)
        .containsExactly(tuple("2", 2L, "1", Optional.of("2")));
    assertThat(Data.value(type, "b").codes())
        .extracting(CodeCount::code, CodeCount::objects, CodeCount::target)
        .containsExactly(
            tuple("X", 2L, Optional.empty()),
            tuple("https://example.org/v/q", 1L, Optional.of("https://example.org/v/q")));
    // the column is no integer, so 1.0 is another code than 1
    assertThat(Data.value(type, "r").addition()).isTrue();
    assertThat(Data.value(type, "r").codes())
        .extracting(CodeCount::code, CodeCount::target)
        .containsExactly(
            tuple("1.0", Optional.empty()),
            tuple("2.0", Optional.empty()),
            tuple("99.0", Optional.empty()),
            tuple("3.0", Optional.empty()));
  }

  @Test
  void numbersThatStandForNothingAreComparedAsNumbers() {
    Data.model(
        dir, "\"a\": { \"type\": \"number\", \"x-ogc-unit\": \"m\", \"x-ogc-nullValues\": [-1] }");
    Data.geoPackage(
        file(), "CREATE TABLE T (h REAL)", Data.listed("T"), "INSERT INTO T VALUES (-1), (5)");
    describe(", \"model\": \"m.json\", \"properties\": { \"a\": { \"from\": \"h\" } }");
    assertThat(Data.value(type(), "a").counts()).isEqualTo(new Counts(1, 0, 1));
  }

  @Test
  void composedValuesNeedAllFields() {
    Data.model(dir, "\"id\": { \"type\": \"string\", \"x-ogc-role\": \"id\" }");
    Data.geoPackage(
        file(),
        "CREATE TABLE T (k TEXT PRIMARY KEY, a TEXT, b INTEGER)",
        Data.listed("T"),
        "INSERT INTO T VALUES ('p', ' x', 7), ('q', 'y', NULL), ('r', NULL, NULL)");
    describe(
        ", \"model\": \"m.json\", \"properties\": { \"id\": { \"from\": [\"a\", \"b\"],"
            + " \"separator\": \"-\" } }");
    assertThat(Data.value(type(), "id").counts()).isEqualTo(new Counts(1, 0, 2));
    assertThat(Data.identifiers(Data.view(dir), 0, "id"))
        .containsExactly("1 WITH_VALUE [x-7]", "2 EMPTY []", "3 EMPTY []");
  }

  private void linked(String key, String... visits) {
    Data.model(
        dir,
        """
        "c": { "type": "string", "enum": ["A", "B"] },
        "id": { "type": "string", "x-ogc-role": "id" },
        "x": { "type": "string" }
        """);
    Data.geoPackage(
        file(),
        "CREATE TABLE T (k " + key + ")",
        "CREATE TABLE V (t, c TEXT, x TEXT, b BLOB)",
        Data.listed("T"),
        Data.listed("V"),
        "INSERT INTO T VALUES (1), (2), (3), (4)",
        "INSERT INTO V VALUES " + String.join(", ", visits));
    String link = ", \"linked\": { \"file\": \"a.gpkg\", \"source\": \"V\", \"via\": \"t\" } }";
    describe(
        ", \"model\": \"m.json\", \"properties\": { \"c\": { \"from\": \"c\""
            + link
            + ", \"id\": { \"from\": \"x\""
            + link
            + ", \"x\": { \"from\": \"b\""
            + link
            + " }");
  }

  @Test
  void linkedValuesComeFromTheObjectsThatPointHere() {
    linked(
        "INTEGER PRIMARY KEY",
        "(1, 'A', 'i1', x'01')",
        "(1, 'A', 'i1', x'01')",
        "('2', NULL, 'i2', NULL)",
        "(2.0, 'B', 'other', NULL)",
        "(3, 'A', NULL, x'02')",
        "(3, 'B', NULL, NULL)",
        "(77, 'A', 'no', NULL)",
        "(NULL, 'A', 'no', NULL)");

    DatasetView view = Data.view(dir);
    ObjectTypeView type = view.objectTypes().getFirst();

    assertThat(Data.value(type, "c").counts()).isEqualTo(new Counts(2, 0, 2));
    assertThat(Data.value(type, "c").codes())
        .extracting(CodeCount::code, CodeCount::objects, c -> c.first().text())
        .containsExactly(tuple("A", 1L, "1"), tuple("B", 1L, "2"));
    assertThat(Data.value(type, "id").counts()).isEqualTo(new Counts(1, 0, 3));
    assertThat(Data.identifiers(view, 0, "id"))
        .containsExactlyInAnyOrder("1 WITH_VALUE [i1]", "2 EMPTY []", "3 EMPTY []", "4 EMPTY []");
    // two images cannot be compared, one alone is a value
    assertThat(Data.value(type, "x").counts()).isEqualTo(new Counts(1, 0, 3));
    assertThat(view.hints())
        .extracting(Hint::code, h -> h.element().orElseThrow(), Hint::objects)
        .containsExactly(
            tuple(Hint.Code.LINK_AMBIGUOUS, "c", OptionalLong.of(1)),
            tuple(Hint.Code.LINK_AMBIGUOUS, "id", OptionalLong.of(1)),
            tuple(Hint.Code.LINK_AMBIGUOUS, "x", OptionalLong.of(1)));
  }

  @Test
  void aKeyColumnWithTextsIsLinkedToo() {
    linked("TEXT PRIMARY KEY", "(4, 'A', 'i', NULL)");
    assertThat(Data.identifiers(Data.view(dir), 0, "id"))
        .containsExactlyInAnyOrder("1 EMPTY []", "2 EMPTY []", "3 EMPTY []", "4 WITH_VALUE [i]");
  }

  /** Links from a table in another file; the description allows that for key columns. */
  private List<String> linkedKeys(String keyType, String keys, String viaType, String visits) {
    Data.model(
        dir,
        """
        "c": { "type": "string", "enum": ["a", "b"] },
        "id": { "type": "string", "x-ogc-role": "id" }
        """);
    Data.geoPackage(
        file(),
        "CREATE TABLE T (k " + keyType + " PRIMARY KEY)",
        Data.listed("T"),
        "INSERT INTO T VALUES " + keys);
    Data.geoPackage(
        dir.resolve("b.gpkg"),
        "CREATE TABLE V (t " + viaType + ", c TEXT)",
        Data.listed("V"),
        "INSERT INTO V VALUES " + visits);
    String link =
        " { \"from\": \"c\", \"linked\":"
            + " { \"file\": \"b.gpkg\", \"source\": \"V\", \"via\": \"t\" } }";
    describe(
        ", \"model\": \"m.json\", \"properties\": { \"c\":" + link + ", \"id\":" + link + " }");
    DatasetView view = Data.view(dir);
    assertThat(view.hints()).isEmpty();
    List<String> codes =
        Data.value(view.objectTypes().getFirst(), "c").codes().stream()
            .map(c -> c.first().text() + " WITH_VALUE [" + c.code() + "]")
            .toList();
    List<String> identifiers = Data.identifiers(view, 0, "id");
    assertThat(identifiers).containsAll(codes);
    return identifiers;
  }

  @Test
  void keysStoredAsTextsAreComparedExactly() {
    assertThat(linkedKeys("TEXT", "('1'), ('1.0')", "TEXT", "('1', 'a'), ('1.0', 'b')"))
        .containsExactlyInAnyOrder("1 WITH_VALUE [a]", "2 WITH_VALUE [b]");
  }

  @Test
  void keysStoredAsNumbersAreComparedByValue() {
    assertThat(
            linkedKeys(
                "INTEGER",
                "(1), (2), (300000000000000000)",
                "REAL",
                "(1, 'a'), (2.5, 'b'), (300000000000000000, 'b')"))
        .containsExactlyInAnyOrder(
            "1 WITH_VALUE [a]", "2 EMPTY []", "300000000000000000 WITH_VALUE [b]");
  }

  @Test
  void keysWithDecimalsFindTextsAndNumbers() {
    assertThat(linkedKeys("REAL", "(1), (2.5), (3)", "", "('1', 'a'), (2.5, 'b'), (3, 'b')"))
        .containsExactlyInAnyOrder("1 WITH_VALUE [a]", "2 WITH_VALUE [b]", "3 WITH_VALUE [b]");
  }

  @Test
  void geometriesHaveTypesAndSystems() {
    Data.geoPackage(
        file(),
        "CREATE TABLE T (fid INTEGER PRIMARY KEY, G BLOB, other BLOB)",
        Data.listed("T"),
        "INSERT INTO gpkg_geometry_columns VALUES ('t', 'g', 7)",
        "INSERT INTO T (G) VALUES ("
            + String.join(
                "), (",
                Data.geometry(7, 1),
                Data.geometry(7, 1001),
                Data.geometry(4258, 0x80000002),
                Data.geometry(0, 9),
                Data.geometry(-1, 3010),
                Data.geometry(12345, 4),
                Data.geometry(7, 11),
                Data.geometry(7, 6),
                Data.geometry(7, 7),
                // an envelope, then big endian
                "x'475000030700000000000000000000000000000000000000000000000000000000000000"
                    + "00000000"
                    + "0000000003'",
                // empty, no geometry at all, cut off, an extension
                "x'4750001107000000'",
                "NULL",
                "x''",
                "x'0102'",
                "'text'",
                "x'4750002107000000'")
            + ")");
    describe("");

    ElementView geometry = Data.element(type(), "G");

    assertThat(geometry.counts()).isEqualTo(new Counts(13, 0, 3));
    assertThat(geometry.geometries())
        .isEqualTo(
            Map.of(
                GeometryType.POINT, 2L,
                GeometryType.LINE, 2L,
                GeometryType.POLYGON, 2L,
                GeometryType.MULTI_POINT, 1L,
                GeometryType.MULTI_LINE, 1L,
                GeometryType.MULTI_POLYGON, 1L,
                GeometryType.OTHER, 4L));
    assertThat(geometry.systems())
        .containsExactly(
            new SystemCount(OptionalInt.of(4258), 1),
            new SystemCount(OptionalInt.of(25832), 7),
            new SystemCount(OptionalInt.empty(), 5));
    assertThat(Data.element(type(), "other").geometries()).isEmpty();
  }

  @Test
  void aDescribedGeometryCountsAlsoIfTheFileDoesNotListIt() {
    Data.geoPackage(
        file(),
        "CREATE TABLE T (g BLOB)",
        Data.listed("T"),
        "INSERT INTO T VALUES (" + Data.geometry(7, 1) + ")",
        "DROP TABLE gpkg_geometry_columns",
        "DROP TABLE gpkg_spatial_ref_sys");
    describe(", \"additions\": { \"g\": { \"format\": \"geometry-point\" } }");
    assertThat(Data.element(type(), "g").systems())
        .containsExactly(new SystemCount(OptionalInt.empty(), 1));
  }

  @Test
  void otherTablesAreHints() {
    Data.geoPackage(
        file(),
        "CREATE TABLE T (rowid TEXT, _rowid_ TEXT)",
        "INSERT INTO T VALUES ('x', 'y')",
        "CREATE TABLE more (a)",
        "INSERT INTO more VALUES (1), (2)",
        "CREATE TABLE unlisted (a)",
        "CREATE TABLE tiles (a)",
        "CREATE VIEW v AS SELECT * FROM more",
        "CREATE VIEW v2 AS SELECT * FROM more",
        "CREATE VIRTUAL TABLE rtree_T_g USING rtree(id, a, b)",
        "CREATE VIRTUAL TABLE words USING fts5(a)",
        "CREATE TABLE gpkg_extensions (a)",
        "CREATE TABLE seq (a INTEGER PRIMARY KEY AUTOINCREMENT)",
        "DROP TABLE seq",
        "INSERT INTO gpkg_contents VALUES ('T', 'attributes'), ('MORE', 'attributes'),"
            + " ('v', 'features'), ('tiles', 'tiles'), ('gone', 'features'), (NULL, NULL)");
    describe("");
    Data.write(dir.resolve("notes.txt"), "x");

    DatasetView view = Data.view(dir);

    assertThat(view.objectTypes().getFirst().objects()).isEqualTo(1);
    assertThat(view.hints())
        .extracting(Hint::code, Hint::file, h -> h.type().orElse(""), Hint::objects)
        .containsExactly(
            tuple(Hint.Code.FILE_NOT_DESCRIBED, "notes.txt", "", OptionalLong.empty()),
            tuple(Hint.Code.OBJECT_TYPE_NOT_DESCRIBED, "a.gpkg", "more", OptionalLong.of(2)),
            tuple(Hint.Code.OBJECT_TYPE_NOT_DESCRIBED, "a.gpkg", "unlisted", OptionalLong.empty()),
            tuple(Hint.Code.OBJECT_TYPE_NOT_DESCRIBED, "a.gpkg", "v", OptionalLong.empty()));
  }

  @Test
  void rowsNeedANumberThatIsNoValueOfAColumn() {
    for (String table :
        List.of(
            "CREATE TABLE T (rowid, _ROWID_, oid)",
            "CREATE TABLE T (a TEXT PRIMARY KEY) WITHOUT ROWID")) {
      Data.geoPackage(dir.resolve("b.gpkg"), table, Data.listed("T"));
      Data.description(dir, Data.type("b.gpkg", "T", ""));
      assertThat(Data.errors(dir))
          .singleElement()
          .satisfies(e -> {
            assertThat(e.code()).isEqualTo("FILE_UNREADABLE");
            assertThat(e.message()).contains("number that SQLite gives");
          });
      assertThat(dir.resolve("b.gpkg").toFile().delete()).isTrue();
    }
  }

  @Test
  void unusualNamesAndGeneratedColumnsAreRead() {
    Data.geoPackage(
        file(),
        "CREATE TABLE \"T'[x]\" (\"a\"\"b'\" TEXT, c AS (length(\"a\"\"b'\")))",
        Data.listed("T''[x]"),
        "INSERT INTO \"T'[x]\" VALUES ('x')");
    Data.description(dir, Data.type("a.gpkg", "T'[x]", ""));
    assertThat(type().elements())
        .extracting(ElementView::name, ElementView::counts)
        .containsExactly(tuple("a\"b'", new Counts(1, 0, 0)), tuple("c", new Counts(1, 0, 0)));
  }

  @Test
  void namesAreMatchedExactly() {
    Data.geoPackage(
        file(),
        "CREATE TABLE T (NAME TEXT)",
        "CREATE TABLE U (a)",
        "CREATE VIEW V AS SELECT * FROM T",
        Data.listed("T"),
        Data.listed("V"));
    Data.description(
        dir,
        String.join(
            ",",
            Data.type(
                "a.gpkg",
                "T",
                ", \"additions\": { \"Name\": { \"type\": \"string\" },"
                    + " \"x/y\": { \"type\": \"string\" } }"),
            Data.type("a.gpkg", "t", ""),
            Data.type("a.gpkg", "U", ""),
            Data.type("a.gpkg", "V", "")));

    DataResult result = Data.read(dir);

    assertThat(((InvalidData) result).limitation()).isEqualTo("DESCRIPTION_INVALID");
    assertThat(((InvalidData) result).errors())
        .extracting(DataError::code, DataError::file, e -> e.pointer().orElseThrow())
        .containsExactly(
            tuple("COLUMN_NOT_FOUND", "dataset-description.json", "/objectTypes/0/additions/Name"),
            tuple("COLUMN_NOT_FOUND", "dataset-description.json", "/objectTypes/0/additions/x~1y"),
            tuple("SOURCE_NOT_FOUND", "dataset-description.json", "/objectTypes/1/source"),
            tuple("SOURCE_NOT_FOUND", "dataset-description.json", "/objectTypes/2/source"),
            tuple("SOURCE_IS_VIEW", "dataset-description.json", "/objectTypes/3/source"));
    assertThat(((InvalidData) result).errors().getFirst().message()).contains("NAME");
  }

  @Test
  void aLinkToWhatDoesNotExistHasItsPlace() {
    linked("INTEGER PRIMARY KEY", "(1, 'A', 'i', NULL)");
    Path description = dir.resolve("dataset-description.json");
    try {
      String text = Files.readString(description);
      Data.write(
          description,
          text.replaceFirst("\"via\": \"t\"", "\"via\": \"T\"")
              .replaceFirst("(?s)(.*)\"source\": \"V\"", "$1\"source\": \"W\""));
    } catch (java.io.IOException e) {
      throw new AssertionError(e);
    }
    assertThat(Data.errors(dir))
        .extracting(DataError::code, e -> e.pointer().orElseThrow())
        .containsExactly(
            tuple("COLUMN_NOT_FOUND", "/objectTypes/0/properties/c/linked/via"),
            tuple("SOURCE_NOT_FOUND", "/objectTypes/0/properties/x/linked/source"));
  }

  @Test
  void aTypeThatOnlyHoldsLinkedValuesIsNoHintAndNoObjectType() {
    linked("INTEGER PRIMARY KEY", "(1, 'A', 'i', NULL)");
    DatasetView view = Data.view(dir);
    assertThat(view.hints()).isEmpty();
    assertThat(view.objectTypes()).hasSize(1);
  }

  @Test
  void identifiersAreOnlyForIdentifiers() {
    linked("INTEGER PRIMARY KEY", "(1, 'A', 'i', NULL)");
    DatasetView view = Data.view(dir);
    assertThat(List.of(1))
        .allSatisfy(i ->
            org.assertj.core.api.Assertions.assertThatThrownBy(() -> Data.identifiers(view, 0, "c"))
                .isInstanceOf(IllegalArgumentException.class));
  }
}
