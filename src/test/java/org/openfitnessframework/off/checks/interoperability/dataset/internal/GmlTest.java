package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** What the view has for GML. */
class GmlTest {

  @TempDir Path dir;

  private void gml(String... objects) {
    Data.gml(dir.resolve("a.gml"), objects);
  }

  private void describe(String more) {
    Data.description(dir, Data.type("a.gml", "t:T", more));
  }

  private ObjectTypeView type() {
    return Data.view(dir).objectTypes().getFirst();
  }

  private static String text(String name) {
    return "\"" + name + "\": { \"type\": \"string\" }";
  }

  @Test
  void everyPropertyIsAnElementAndHasThreeNumbers() {
    gml(
        "<t:T><t:a>x</t:a><t:b nilReason='unknown'/><gml:boundedBy><gml:Null>y</gml:Null>"
            + "</gml:boundedBy></t:T>",
        "<t:T><t:a> \n</t:a><t:b xlink:href='#1' nilReason='x'/></t:T>",
        "<t:T><t:a><t:In><t:deep>1</t:deep></t:In></t:a><t:b xsi:nil='true'/></t:T>",
        "<t:T><t:a><t:In><t:deep xlink:href='urn:x'/></t:In></t:a><t:b xlink:href=' '/></t:T>",
        "<t:T><t:a/><t:a>second</t:a><t:b nilReason=''/></t:T>");
    describe("");

    ObjectTypeView type = type();

    assertThat(type.objects()).isEqualTo(5);
    assertThat(type.elements())
        .extracting(ElementView::name, ElementView::described, ElementView::counts)
        .containsExactly(
            tuple("t:a", false, new Counts(4, 0, 1)), tuple("t:b", false, new Counts(1, 1, 3)));
    assertThat(type.elements().getFirst().nested()).containsExactly("t:a/t:In", "t:a/t:In/t:deep");
  }

  @Test
  void nestedElementsCountIfTheDescriptionNamesThem() {
    gml(
        "<t:T gml:id='i'><t:a><t:In c='1'><t:x>1</t:x><t:y/></t:In></t:a><t:r xlink:href='#i'/>"
            + "</t:T>",
        "<t:T><t:a nilReason='secret'/></t:T>",
        "<t:T/>");
    describe(
        ", \"additions\": { "
            + String.join(
                ",", text("t:a/t:In/t:x"), text("t:r/@xlink:href"), text("@gml:id"), text("t:no"))
            + " }");

    DatasetView view = Data.view(dir);

    assertThat(view.objectTypes().getFirst().elements())
        .extracting(
            ElementView::name,
            e -> e.container().orElse(""),
            ElementView::described,
            ElementView::found,
            ElementView::counts)
        .containsExactly(
            // the property says why everything in it is empty
            tuple("t:a/t:In/t:x", "t:a", true, true, new Counts(1, 1, 1)),
            tuple("t:r/@xlink:href", "t:r", true, true, new Counts(1, 0, 2)),
            tuple("@gml:id", "", true, true, new Counts(1, 0, 2)),
            tuple("t:no", "", true, false, new Counts(0, 0, 3)),
            tuple("t:a", "", true, true, new Counts(1, 1, 1)),
            tuple("t:r", "", true, true, new Counts(1, 0, 2)));
    assertThat(Data.element(view.objectTypes().getFirst(), "t:a").nested())
        .containsExactly("t:a/t:In", "t:a/t:In/t:y");
    assertThat(view.hints())
        .extracting(Hint::code, h -> h.type().orElseThrow(), h -> h.element().orElseThrow())
        .containsExactly(tuple(Hint.Code.PATH_NEVER_FOUND, "t:T", "t:no"));
  }

  @Test
  void prefixesOnlyStandForNamespaces() {
    Data.write(
        dir.resolve("a.gml"),
        "<C xmlns='urn:t' xmlns:g='http://www.opengis.net/gml/3.2'><g:featureMembers>"
            + "<T g:id='x'><a>1</a></T><o:T xmlns:o='urn:t'><o:a>2</o:a></o:T>"
            + "<T xmlns='urn:other'/></g:featureMembers></C>");
    describe(", \"additions\": { " + text("t:a") + " }");

    DatasetView view = Data.view(dir);

    assertThat(view.objectTypes().getFirst().elements())
        .extracting(ElementView::name, ElementView::counts)
        .containsExactly(tuple("a", new Counts(2, 0, 0)));
    assertThat(view.hints())
        .extracting(h -> h.type().orElseThrow(), Hint::objects)
        .containsExactly(tuple("T", OptionalLong.of(1)));
  }

  @ParameterizedTest
  @CsvSource({
    "gml:FeatureCollection, gml:featureMember",
    "w:FeatureCollection, w:member",
    "t:Any, t:member",
    "t:T, t:featureMember"
  })
  void membersOfACollectionAreObjects(String root, String member) {
    Data.write(
        dir.resolve("a.gml"),
        "<%1$s xmlns:t='urn:t' xmlns:gml='http://www.opengis.net/gml/3.2'".formatted(root)
            + " xmlns:w='http://www.opengis.net/wfs/2.0'><t:before>x</t:before><%2$s><t:T/></%2$s>"
                .formatted(root, member)
            + "<%2$s><t:T><t:member>no</t:member></t:T></%2$s></%1$s>".formatted(root, member));
    describe("");
    assertThat(type().objects()).isEqualTo(2);
  }

  @Test
  void aRootThatIsNoCollectionIsTheObject() {
    Data.write(
        dir.resolve("a.gml"),
        "\n  <t:T xmlns:t='urn:t' xmlns:gml='http://www.opengis.net/gml/3.2'><t:c>A</t:c></t:T>");
    describe(", \"additions\": { \"t:c\": { \"type\": \"string\", \"enum\": [\"A\"] } }");
    assertThat(type().objects()).isEqualTo(1);
    // without an id the address is the position
    assertThat(Data.value(type(), "t:c").codes())
        .extracting(c -> c.first().text())
        .containsExactly("2:3");
  }

  @Test
  void aCollectionWithoutObjectsIsValidAndAnotherNameIsNot() {
    gml();
    describe(", \"additions\": { " + text("t:a") + " }");
    assertThat(type().objects()).isZero();
    assertThat(Data.view(dir).hints()).isEmpty();

    gml("<t:Other/>");
    assertThat(Data.errors(dir))
        .extracting(DataError::code, e -> e.pointer().orElseThrow())
        .containsExactly(tuple("SOURCE_NOT_FOUND", "/objectTypes/0/source"));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {"a", "t:a/", "/t:a", "t:a//t:b", "@id", "@t:a/t:b", "t:a b", "t:1", "t:a:b", "t:"})
  void anotherFormOfAPathIsInvalid(String path) {
    gml("<t:T/>");
    describe(", \"additions\": { " + text(path) + " }");
    assertThat(Data.errors(dir)).extracting(DataError::code).containsExactly("PATH_INVALID");
  }

  @Test
  void prefixesMustBeDeclared() {
    gml("<t:T/>");
    Data.description(
        dir,
        Data.type("a.gml", "u:T", "")
            + ","
            + Data.type("a.gml", "T", "")
            + ","
            + Data.type("a.gml", "t:T", ", \"additions\": { " + text("t:a/v:b") + " }"));
    assertThat(Data.errors(dir))
        .extracting(DataError::code, e -> e.pointer().orElseThrow())
        .containsExactly(
            tuple("PREFIX_UNKNOWN", "/objectTypes/0/source"),
            tuple("SOURCE_NOT_FOUND", "/objectTypes/1/source"),
            tuple("PREFIX_UNKNOWN", "/objectTypes/2/additions/t:a~1v:b"));
  }

  @Test
  void everyCodeOfARepeatedPropertyIsCounted() {
    gml(
        "<t:T gml:id='o1'><t:c> A </t:c><t:c>B</t:c><t:c>A</t:c></t:T>",
        "<t:T gml:id='o2'><t:c xlink:href='urn:c:B'/><t:c>N</t:c></t:T>",
        "<t:T gml:id='o3'><t:c>N</t:c></t:T>",
        "<t:T gml:id='o4'><t:c><t:Code><![CDATA[A]]></t:Code>\n</t:c></t:T>");
    describe(
        ", \"additions\": { \"t:c\": { \"type\": \"string\", \"enum\": [\"A\"],"
            + " \"x-ogc-nullValues\": [\"N\"] } }");
    ValueView codes = Data.value(type(), "t:c");
    assertThat(codes.counts()).isEqualTo(new Counts(3, 0, 1));
    assertThat(codes.codes())
        .extracting(CodeCount::code, CodeCount::objects, c -> c.first().text(), CodeCount::target)
        .containsExactly(
            tuple("A", 2L, "o1", Optional.of("A")),
            tuple("B", 1L, "o1", Optional.empty()),
            tuple("urn:c:B", 1L, "o2", Optional.empty()));
  }

  @Test
  void aMappedCodeCanStandForNothing() {
    Data.model(
        dir,
        """
        "c": { "type": "string", "x-ogc-codelistUri": "https://example.org/v",
               "oneOf": [ { "const": "https://example.org/v/none", "title": "Not known" } ],
               "x-ogc-nullValues": ["https://example.org/v/none"] }
        """);
    gml("<t:T><t:c>9</t:c></t:T>");
    describe(
        ", \"model\": \"m.json\", \"properties\": { \"c\": { \"from\": \"t:c\","
            + " \"codes\": { \"9\": \"none\" } } }");
    assertThat(Data.value(type(), "c").counts()).isEqualTo(new Counts(0, 1, 0));
    assertThat(Data.value(type(), "c").codes()).isEmpty();
  }

  @Test
  void aComposedValueIsEmptyWithReasonOnlyIfEveryEmptyFieldHasOne() {
    Data.model(dir, "\"id\": { \"type\": \"string\", \"x-ogc-role\": \"id\" }");
    gml(
        "<t:T gml:id='o1'><t:a>1</t:a><t:b>\n 2 </t:b></t:T>",
        "<t:T gml:id='o2'><t:a>1</t:a><t:b nilReason='x'/></t:T>",
        "<t:T gml:id='o3'><t:b nilReason='x'/></t:T>");
    describe(
        ", \"model\": \"m.json\", \"properties\": { \"id\": { \"from\": [\"t:a\", \"t:b\"],"
            + " \"separator\": \"\" } }");
    assertThat(Data.value(type(), "id").counts()).isEqualTo(new Counts(1, 1, 1));
    assertThat(Data.identifiers(Data.view(dir), 0, "id"))
        .containsExactly("o1 WITH_VALUE [12]", "o2 EMPTY_WITH_REASON []", "o3 EMPTY []");
  }

  private void linked(String via) {
    Data.model(
        dir,
        """
        "c": { "type": "string", "enum": ["A", "B"] },
        "id": { "type": "string", "x-ogc-role": "id" }
        """);
    String link =
        ", \"linked\": { \"file\": \"a.gml\", \"source\": \"t:V\", \"via\": \"" + via + "\" } }";
    describe(
        ", \"model\": \"m.json\", \"properties\": { \"c\": { \"from\": \"t:c\""
            + link
            + ", \"id\": { \"from\": \"t:c\""
            + link
            + " }");
  }

  @ParameterizedTest
  @ValueSource(strings = {"t:of", "t:of/@xlink:href"})
  void linkedValuesAreFoundByIdWhereverTheyStand(String via) {
    gml(
        "<t:V><t:of xlink:href='#o1'/><t:c>A</t:c></t:V>",
        "<t:T gml:id='o1'/>",
        "<t:T gml:id='o2'/>",
        "<t:T gml:id='o2'/>",
        "<t:T gml:id='o3'/>",
        "<t:T gml:id='o4'/>",
        "<t:T/>",
        "<t:V><t:of xlink:href='#o2'/><t:of xlink:href='#o3'/><t:c>B</t:c></t:V>",
        "<t:V><t:of xlink:href='#o2'/><t:c>A</t:c></t:V>",
        "<t:V><t:of xlink:href='#o4'/><t:c nilReason='x'/></t:V>",
        "<t:V><t:of xlink:href='other.gml#o4'/><t:c>A</t:c></t:V>");
    linked(via);

    DatasetView view = Data.view(dir);

    assertThat(Data.value(view.objectTypes().getFirst(), "c").counts())
        .isEqualTo(new Counts(2, 1, 3));
    assertThat(view.hints())
        .extracting(Hint::code, Hint::objects)
        .containsExactly(
            tuple(Hint.Code.LINK_AMBIGUOUS, OptionalLong.of(2)),
            tuple(Hint.Code.LINK_AMBIGUOUS, OptionalLong.of(2)));
    assertThat(Data.identifiers(view, 0, "id"))
        .containsExactlyInAnyOrder(
            "o1 WITH_VALUE [A]",
            "o2 EMPTY []",
            "o2 EMPTY []",
            "o3 WITH_VALUE [B]",
            "o4 EMPTY_WITH_REASON []",
            "8:11 EMPTY []");
  }

  @Test
  void aLinkFindsNoObjectInAnotherFile() {
    Data.model(
        dir,
        """
        "c": { "type": "string", "enum": ["A", "B"] },
        "id": { "type": "string", "x-ogc-role": "id" }
        """);
    Data.gml(dir.resolve("a.gml"), "<t:T gml:id='o1'/>");
    Data.gml(
        dir.resolve("b.gml"),
        "<t:T gml:id='o1'/>",
        "<t:V><t:of xlink:href='#o1'/><t:c>A</t:c></t:V>");
    Data.geoPackage(
        dir.resolve("c.gpkg"),
        "CREATE TABLE T (k TEXT PRIMARY KEY)",
        Data.listed("T"),
        "INSERT INTO T VALUES ('o1')");
    String link =
        " { \"from\": \"t:c\", \"linked\":"
            + " { \"file\": \"b.gml\", \"source\": \"t:V\", \"via\": \"t:of\" } }";
    String more =
        ", \"model\": \"m.json\", \"properties\": { \"c\":" + link + ", \"id\":" + link + " }";
    Data.description(
        dir,
        String.join(
            ",",
            Data.type("a.gml", "t:T", more),
            Data.type("b.gml", "t:T", more),
            Data.type("c.gpkg", "T", more)));

    DatasetView view = Data.view(dir);

    assertThat(view.hints()).isEmpty();
    assertThat(view.objectTypes())
        .extracting(t -> Data.value(t, "c").counts(), t -> Data.value(t, "c").codes().size())
        .containsExactly(
            tuple(new Counts(0, 0, 1), 0),
            tuple(new Counts(1, 0, 0), 1),
            tuple(new Counts(0, 0, 1), 0));
    assertThat(Data.identifiers(view, 0, "id")).containsExactly("o1 EMPTY []");
    assertThat(Data.identifiers(view, 1, "id")).containsExactly("o1 WITH_VALUE [A]");
    assertThat(Data.identifiers(view, 2, "id")).containsExactly("1 EMPTY []");
  }

  @Test
  void aLinkToAnObjectTypeThatDoesNotOccurIsAnError() {
    gml("<t:T gml:id='o1'/>");
    linked("t:of");
    assertThat(Data.errors(dir))
        .extracting(DataError::code, e -> e.pointer().orElseThrow())
        .containsExactly(
            tuple("SOURCE_NOT_FOUND", "/objectTypes/0/properties/c/linked/source"),
            tuple("SOURCE_NOT_FOUND", "/objectTypes/0/properties/id/linked/source"));
  }

  private static String geometry(String name, String attributes, String content) {
    return "<t:T><t:g><gml:%1$s %2$s>%3$s</gml:%1$s></t:g></t:T>"
        .formatted(name, attributes, content);
  }

  @Test
  void geometriesHaveTypesAndSystems() {
    String http = "srsName='http://www.opengis.net/def/crs/EPSG/0/25832'";
    String pos = "<gml:pos>1 2</gml:pos>";
    gml(
        geometry("Point", http, pos),
        geometry(
            "LineString", "srsName='urn:ogc:def:crs:EPSG::25832'", "<gml:posList>1</gml:posList>"),
        geometry("Curve", "srsName='urn:ogc:def:crs:EPSG:6.9:25832'", pos),
        geometry("Polygon", "srsName='EPSG:25832'", pos),
        geometry("Surface", "", pos),
        geometry("MultiPoint", "", "<gml:Point " + http + ">" + pos + "</gml:Point>"),
        geometry(
            "MultiCurve",
            http,
            "<gml:LineString srsName='urn:ogc:def:crs:EPSG::4258'>" + pos + "</gml:LineString>"),
        geometry("MultiSurface", http, "<gml:name>no coordinates</gml:name>"),
        geometry("Solid", http, pos),
        geometry("Point", http, " "),
        // inside a nested property, with the system around it
        "<t:T><t:g srsName='urn:ogc:def:crs:EPSG::4258'><t:In><t:h><gml:Point>"
            + pos
            + "</gml:Point></t:h></t:In></t:g></t:T>");
    describe("");

    ElementView geometry = Data.element(type(), "t:g");

    assertThat(geometry.counts()).isEqualTo(new Counts(10, 0, 1));
    assertThat(geometry.geometries())
        .isEqualTo(
            Map.of(
                GeometryType.POINT, 2L,
                GeometryType.LINE, 2L,
                GeometryType.POLYGON, 2L,
                GeometryType.MULTI_POINT, 1L,
                GeometryType.MULTI_LINE, 1L,
                GeometryType.MULTI_POLYGON, 1L,
                GeometryType.OTHER, 1L));
    assertThat(geometry.systems())
        .containsExactly(
            new SystemCount(OptionalInt.of(4258), 2),
            new SystemCount(OptionalInt.of(25832), 6),
            new SystemCount(OptionalInt.empty(), 2));
  }

  @Test
  void theSameTypeInTwoFilesHasTwoEntries() {
    gml("<t:T/>");
    Data.gml(dir.resolve("b.gml"), "<t:T/>", "<t:T/>");
    Data.description(dir, Data.type("a.gml", "t:T", "") + "," + Data.type("b.gml", "t:T", ""));
    assertThat(Data.view(dir).objectTypes())
        .extracting(ObjectTypeView::objects)
        .isEqualTo(List.of(1L, 2L));
  }
}
