package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Part;

/** Links with several elements, with a key of their own, and that lead nowhere (PROJ-23). */
class LinkTest {

  @TempDir Path dir;

  @BeforeEach
  void model() {
    Data.model(
        dir,
        """
        "c": { "type": "string", "enum": ["A", "B"] },
        "id": { "type": "string", "x-ogc-role": "id" }
        """);
  }

  private void gml(String... objects) {
    Data.gml(dir.resolve("a.gml"), objects);
  }

  /** Describes {@code t:T}, whose code and identifier are on {@code t:V}. */
  private void linked(String link) {
    describe("a.gml", "t:", link);
  }

  private void describe(String file, String prefix, String link) {
    String value =
        "{ \"from\": \"%2$sc\", \"linked\": { \"file\": \"%1$s\", \"source\": \"%2$sV\", %3$s } }"
            .formatted(file, prefix, link);
    Data.description(
        dir,
        Data.type(
            file,
            prefix + "T",
            ", \"model\": \"m.json\", \"properties\": { \"c\": %1$s, \"id\": %1$s }"
                .formatted(value)));
  }

  private ValueView code() {
    return Data.value(Data.view(dir).objectTypes().getFirst(), "c");
  }

  private static String thing(String id, String content) {
    return "<t:T gml:id='" + id + "'>" + content + "</t:T>";
  }

  private static String holder(String id, String content, String code) {
    return "<t:V gml:id='" + id + "'>" + content + "<t:c>" + code + "</t:c></t:V>";
  }

  // ---- several elements ----------------------------------------------------------------------

  @Test
  void referencesInAllElementsCountAndTheSameObjectOnce() {
    gml(
        holder("v1", "<t:a xlink:href='#o1'/><t:b xlink:href='#o1'/>", "A"),
        holder("v2", "<t:b xlink:href='#o2'/><t:b xlink:href='#o3'/>", "B"),
        holder("v3", "<t:a xlink:href='#x'/><t:b xlink:href='#x'/><t:b xlink:href='#y'/>", "B"),
        thing("o1", ""),
        thing("o2", ""),
        thing("o3", ""));
    linked("\"via\": [\"t:a\", \"t:b\", \"t:a\"]");

    assertThat(code().counts()).isEqualTo(new Counts(3, 0, 0));
    assertThat(code().lost()).contains(new LostReferences("t:V", 2, Part.id("v3")));
    assertThat(Data.view(dir).hints()).isEmpty();
    assertThat(Data.identifiers(Data.view(dir), 0, "id"))
        .containsExactlyInAnyOrder("o1 WITH_VALUE [A]", "o2 WITH_VALUE [B]", "o3 WITH_VALUE [B]");
  }

  @Test
  void inAGeoPackageTwoColumnsCanPointToTheSameTable() {
    Data.geoPackage(
        dir.resolve("a.gpkg"),
        "CREATE TABLE T (fid INTEGER PRIMARY KEY, no)",
        "CREATE TABLE V (fid INTEGER PRIMARY KEY, l, r, c)",
        Data.listed("T"),
        Data.listed("V"),
        "INSERT INTO T VALUES (1, 'x'), (2, 'y'), (3, 'z')",
        "INSERT INTO V VALUES (1, 1, 2, 'A'), (2, NULL, 3, 'B'), (3, 9, ' ', 'B')");
    describe("a.gpkg", "", "\"via\": [\"l\", \"r\"]");

    assertThat(code().counts()).isEqualTo(new Counts(3, 0, 0));
    // the key 9, and a cell with only a space; NULL is no reference
    assertThat(code().lost()).contains(new LostReferences("V", 2, Part.row(3)));
  }

  // ---- a key of their own --------------------------------------------------------------------

  @Test
  void referencesNameAPropertyOfTheObject() {
    gml(
        thing("g1", "<t:no>1</t:no>"),
        thing("g2", "<t:no>2</t:no>"),
        thing("g3", "<t:no>2</t:no>"),
        thing("1", ""),
        holder("v1", "<t:of xlink:href='1'/>", "A"),
        holder("v2", "<t:of>2</t:of>", "B"),
        holder("v3", "<t:of xlink:href='#g1'/>", "B"));
    linked("\"via\": \"t:of\", \"to\": \"t:no\"");

    // two objects with the same number both have the value (EC-10)
    assertThat(code().counts()).isEqualTo(new Counts(3, 0, 1));
    assertThat(code().lost()).contains(new LostReferences("t:V", 1, Part.id("v3")));
    assertThat(Data.element(Data.view(dir).objectTypes().getFirst(), "t:no").described()).isTrue();
    assertThat(Data.identifiers(Data.view(dir), 0, "id"))
        .containsExactlyInAnyOrder(
            "g1 WITH_VALUE [A]", "g2 WITH_VALUE [B]", "g3 WITH_VALUE [B]", "1 EMPTY []");
  }

  @Test
  void anObjectWithSeveralKeysIsOnlyClearIfTheirValuesAgree() {
    gml(
        thing("g1", "<t:no>1</t:no><t:no>2</t:no>"),
        thing("g2", "<t:no>2</t:no><t:no>3</t:no>"),
        thing("g3", "<t:no>9</t:no><t:no>1</t:no>"),
        holder("v1", "<t:of xlink:href='#1'/>", "A"),
        holder("v2", "<t:of xlink:href='#2'/>", "B"),
        holder("v3", "<t:of xlink:href='#3'/>", "B"));
    linked("\"via\": \"t:of\", \"to\": \"t:no\"");

    ValueView code = code();

    assertThat(code.counts()).isEqualTo(new Counts(2, 0, 1));
    assertThat(code.lost()).isEmpty();
    assertThat(Data.view(dir).hints())
        .extracting(Hint::code)
        .containsOnly(Hint.Code.LINK_AMBIGUOUS);
  }

  @Test
  void aKeyColumnOfAGeoPackageMayBeAnother() {
    Data.geoPackage(
        dir.resolve("a.gpkg"),
        "CREATE TABLE T (fid INTEGER PRIMARY KEY, no)",
        "CREATE TABLE V (fid INTEGER PRIMARY KEY, t, c)",
        Data.listed("T"),
        Data.listed("V"),
        "INSERT INTO T VALUES (1, 7), (2, 'x#7'), (3, NULL)",
        "INSERT INTO V VALUES (1, 7.0, 'A'), (2, 'x#7', 'B'), (3, 1, 'B')");
    describe("a.gpkg", "", "\"via\": \"t\", \"to\": \"no\"");

    assertThat(code().counts()).isEqualTo(new Counts(2, 0, 1));
    assertThat(code().lost()).contains(new LostReferences("V", 1, Part.row(3)));
  }

  @Test
  void whatDoesNotExistIsNamedWithItsPlace() {
    Data.geoPackage(
        dir.resolve("a.gpkg"),
        "CREATE TABLE T (fid INTEGER PRIMARY KEY)",
        "CREATE TABLE V (fid INTEGER PRIMARY KEY, t, c)",
        Data.listed("T"),
        Data.listed("V"));
    describe("a.gpkg", "", "\"via\": [\"t\", \"u\"], \"to\": \"no\"");

    assertThat(Data.errors(dir))
        .extracting(DataError::code, e -> e.pointer().orElseThrow())
        .containsExactly(
            tuple("COLUMN_NOT_FOUND", "/objectTypes/0/properties/c/linked/via/1"),
            tuple("COLUMN_NOT_FOUND", "/objectTypes/0/properties/c/linked/to"),
            tuple("COLUMN_NOT_FOUND", "/objectTypes/0/properties/id/linked/via/1"),
            tuple("COLUMN_NOT_FOUND", "/objectTypes/0/properties/id/linked/to"));
  }

  @Test
  void aPathThatNoObjectHasIsAHint() {
    gml(thing("o1", ""), holder("v1", "<t:of xlink:href='#o1'/>", "A"));
    linked("\"via\": [\"t:of\", \"t:off\"], \"to\": \"t:no\"");

    DatasetView view = Data.view(dir);

    assertThat(view.hints())
        .extracting(Hint::code, h -> h.element().orElseThrow())
        .contains(
            tuple(Hint.Code.PATH_NEVER_FOUND, "t:off"), tuple(Hint.Code.PATH_NEVER_FOUND, "t:no"));
    assertThat(code().counts()).isEqualTo(new Counts(0, 0, 1));
  }

  // ---- references that lead nowhere ----------------------------------------------------------

  @Test
  void emptyReferencesNameNothingAndCount() {
    gml(
        thing("o1", ""),
        holder("v1", "<t:of xlink:href='#o1'/>", "A"),
        holder("v2", "<t:of xlink:href=''/>", "A"),
        holder("v3", "<t:of/><t:of> </t:of><t:of xlink:href='#'/>", "A"),
        holder("v4", "<t:of nilReason='unknown'/>", "A"),
        holder("v5", "", "A"),
        holder("v6", "<t:of xlink:href='#x'/>", "A"));

    for (String via : List.of("t:of", "t:of/@xlink:href")) {
      linked("\"via\": \"" + via + "\"");
      assertThat(code().counts()).isEqualTo(new Counts(1, 0, 0));
      // as an attribute, an element without it holds no reference
      assertThat(code().lost())
          .contains(new LostReferences("t:V", via.equals("t:of") ? 5 : 3, Part.id("v2")));
    }
  }

  @Test
  void theFirstLostReferenceIsTheFirstInTheData() {
    gml(
        holder("v1", "<t:of xlink:href='#o1'/>", "A"),
        holder("v2", "<t:of xlink:href='#x'/>", "A"),
        holder("v3", "<t:of xlink:href='#'/>", "A"),
        holder("v4", "<t:of xlink:href='#x'/>", "A"),
        thing("o1", ""));
    linked("\"via\": \"t:of\"");
    assertThat(code().lost()).contains(new LostReferences("t:V", 3, Part.id("v2")));
  }

  @Test
  void referencesThatAllLeadSomewhereAreNotLost() {
    gml(thing("o1", ""), holder("v1", "<t:of xlink:href='#o1'/>", "A"));
    linked("\"via\": \"t:of\"");
    assertThat(code().lost()).isEqualTo(Optional.empty());
    // nobody asked for the objects without a value
    assertThat(code().gaps()).isEqualTo(Gaps.UNKNOWN);
  }
}
