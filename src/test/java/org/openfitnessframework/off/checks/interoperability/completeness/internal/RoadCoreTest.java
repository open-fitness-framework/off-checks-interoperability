package org.openfitnessframework.off.checks.interoperability.completeness.internal;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.openfitnessframework.off.checks.interoperability.completeness.internal.Completeness.Run;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.Data;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.ObjectTypeView;
import org.openfitnessframework.off.checks.interoperability.description.internal.CodeList;
import org.openfitnessframework.off.checks.interoperability.description.internal.Element;
import org.openfitnessframework.off.checks.interoperability.description.internal.Location;
import org.openfitnessframework.off.checks.interoperability.description.internal.Model;
import org.openfitnessframework.off.checks.interoperability.description.internal.ObjectType;
import org.openfitnessframework.off.checks.interoperability.e2e.InspireRoads;
import org.openfitnessframework.off.core.canon.Digests;
import org.openfitnessframework.off.core.json.JsonArray;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.JsonString;
import org.openfitnessframework.off.core.json.JsonValue;
import org.openfitnessframework.off.core.json.OffJson;

/** The published road core model and the descriptions for INSPIRE data (PROJ-23). */
class RoadCoreTest {

  private static final String REGISTRY = "http://inspire.ec.europa.eu/codelist/";
  private static final Path EXPORTS = InspireRoads.ARTIFACTS.resolve("codelists/inspire");

  @TempDir Path root;

  private static String text(Path file) {
    try {
      return Files.readString(file, UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static JsonObject json(Path file) {
    return (JsonObject) OffJson.parse(text(file).getBytes(UTF_8)).value();
  }

  /** What is at these names, one inside the other. */
  private static JsonValue at(JsonValue value, String... names) {
    JsonValue result = value;
    for (String name : names) {
      result = Objects.requireNonNull(((JsonObject) result).members().get(name), name);
    }
    return result;
  }

  private static String string(JsonValue value, String... names) {
    return ((JsonString) at(value, names)).value();
  }

  private Path dataset(String version) {
    try {
      return InspireRoads.create(Files.createDirectory(root.resolve(version)), version);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static List<ObjectType> types(Path folder) {
    return Data.view(folder).objectTypes().stream().map(ObjectTypeView::description).toList();
  }

  private static Model model(ObjectType type) {
    return type.model().orElseThrow();
  }

  private Run run(Path folder) {
    return Completeness.run(
        folder, root, Completeness.pinned(InspireRoads.MODELS.toArray(Path[]::new)));
  }

  // ---- the model -----------------------------------------------------------------------------

  @Test
  void theModelsHaveExactlyTheseProperties() {
    List<String> rows = new ArrayList<>();
    for (Path file : InspireRoads.MODELS) {
      JsonObject model = json(file);
      String name = String.valueOf(file.getFileName());
      assertThat(string(model, "$id"))
          .isEqualTo("https://open-fitness-framework.org/models/road-core/0.1/" + name);
      List<String> required =
          ((JsonArray) at(model, "required"))
              .elements().stream().map(v -> ((JsonString) v).value()).toList();
      ((JsonObject) at(model, "properties"))
          .members()
          .forEach((property, schema) -> {
            Map<String, JsonValue> members = ((JsonObject) schema).members();
            StringBuilder row = new StringBuilder(name + " " + property);
            row.append(required.contains(property) ? " yes" : " no");
            for (String member :
                List.of(
                    "type", "format", "x-ogc-role", "x-ogc-collectionId", "x-ogc-codelistUri")) {
              if (members.containsKey(member)) {
                row.append(' ').append(string(schema, member).replace(REGISTRY, ""));
              }
            }
            rows.add(row.toString());
          });
    }
    assertThat(rows)
        .containsExactly(
            "road-link.json id yes string id",
            "road-link.json geometry yes geometry-linestring primary-geometry",
            "road-link.json startNode yes string reference road-node",
            "road-link.json endNode yes string reference road-node",
            "road-link.json functionalRoadClass yes string FunctionalRoadClassValue",
            "road-link.json formOfWay no string FormOfWayValue",
            "road-link.json nationalRoadNumber no string",
            "road-link.json europeanRouteNumber no string",
            "road-node.json id yes string id",
            "road-node.json geometry yes geometry-point primary-geometry",
            "road-node.json formOfRoadNode no string FormOfRoadNodeValue");
  }

  @Test
  void theCodesAreThoseOfTheExports() {
    Map<String, String> places =
        Map.of(
            "FunctionalRoadClassValue", "0/functionalRoadClass/10",
            "FormOfWayValue", "0/formOfWay/12",
            "FormOfRoadNodeValue", "1/formOfRoadNode/8");
    JsonArray sources = (JsonArray) at(json(EXPORTS.resolve("sources.json")), "exports");
    assertThat(sources.elements()).hasSize(3);
    for (JsonValue source : sources.elements()) {
      Path file = EXPORTS.resolve(string(source, "file"));
      assertThat(Digests.sha256(text(file).getBytes(UTF_8)).value())
          .isEqualTo(string(source, "sha256"));
      assertThat(string(source, "date")).matches("\\d{4}-\\d{2}-\\d{2}");
      JsonObject export = json(file);
      String list = string(export, "codelist", "id");
      String name = list.replace(REGISTRY, "");
      assertThat(string(source, "address"))
          .isEqualTo("https://inspire.ec.europa.eu/codelist/" + name + "/" + name + ".en.json");

      List<List<String>> expected = new ArrayList<>();
      for (JsonValue item : ((JsonArray) at(export, "codelist", "containeditems")).elements()) {
        expected.add(
            List.of(
                string(item, "value", "id"),
                string(item, "value", "label", "text"),
                string(item, "value", "definition", "text")));
      }
      String[] place = Objects.requireNonNull(places.get(name)).split("/", -1);
      JsonValue property =
          at(json(InspireRoads.MODELS.get(Integer.parseInt(place[0]))), "properties", place[1]);
      assertThat(string(property, "x-ogc-codelistUri")).isEqualTo(list);
      assertThat(
              ((JsonArray) at(property, "oneOf"))
                  .elements().stream()
                      .map(c ->
                          List.of(string(c, "const"), string(c, "title"), string(c, "description")))
                      .toList())
          .containsExactlyInAnyOrderElementsOf(expected)
          .hasSize(Integer.parseInt(place[2]))
          .allMatch(c -> c.getFirst().startsWith(list + "/"));
    }
  }

  // ---- the descriptions ----------------------------------------------------------------------

  @ParameterizedTest
  @ValueSource(strings = {"4.0", "5.0"})
  void everyPropertyOfTheSchemasIsLocatedOrExplained(String version) {
    JsonObject schemas =
        json(Path.of("src/test/resources/fixtures/inspire-road-properties-" + version + ".json"));
    List<ObjectType> types = types(dataset(version));
    assertThat(types)
        .extracting(ObjectType::source)
        .containsExactly("tn-ro:RoadLink", "tn-ro:RoadNode");
    for (ObjectType type : types) {
      assertThat(type.withoutLocation()).isEmpty();
      // where the description looks on the object itself, by the first step of the path
      List<String> described = new ArrayList<>();
      for (Location location : type.locations().values()) {
        if (location.linked().isEmpty()) {
          location.from().forEach(from -> described.add(from.split("/", 2)[0]));
        }
      }
      Map<String, String> explained = new LinkedHashMap<>();
      type.additions().forEach(a -> explained.put(a.name(), a.description().orElseThrow()));
      explained.remove("@gml:id");
      described.addAll(explained.keySet());

      List<String> expected = new ArrayList<>();
      for (JsonValue property : ((JsonArray) at(schemas, type.source())).elements()) {
        String name = string(property, "name");
        expected.add(name);
        if (explained.containsKey(name) && at(property, "definition") instanceof JsonString d) {
          assertThat(explained).containsEntry(name, d.value());
        }
      }
      assertThat(described.stream().distinct()).containsExactlyInAnyOrderElementsOf(expected);
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"4.0", "5.0"})
  void everyFormOfACodeIsMapped(String version) {
    int lists = 0;
    for (ObjectType type : types(dataset(version))) {
      for (Element element : model(type).elements()) {
        if (element.codes().isEmpty()) {
          continue;
        }
        lists++;
        Map<String, Optional<String>> codes = type.location(element).orElseThrow().codes();
        List<CodeList.Code> listed = element.codes().get().codes();
        assertThat(codes).hasSize(3 * listed.size());
        for (CodeList.Code code : listed) {
          String address = code.value();
          assertThat(codes)
              .containsEntry(address, Optional.of(address))
              .containsEntry(address.replace("http:", "https:"), Optional.of(address))
              .containsEntry(address.substring(address.lastIndexOf('/') + 1), Optional.of(address));
        }
      }
    }
    assertThat(lists).isEqualTo(3);
  }

  @ParameterizedTest
  @ValueSource(strings = {"4.0", "5.0"})
  void theTestDataIsComplete(String version) {
    Path folder = dataset(version);
    complete(folder);
  }

  /** Every property of every object has a value and no reference is lost. */
  private void complete(Path folder) {
    List<ObjectTypeView> types = Data.view(folder).objectTypes();
    assertThat(types).extracting(ObjectTypeView::objects).containsExactly(5L, 4L);
    for (ObjectTypeView type : types) {
      type.values().stream()
          .filter(v -> !v.addition())
          .forEach(v -> {
            assertThat(v.counts().withValue()).as(v.element().name()).isEqualTo(type.objects());
            assertThat(v.codes()).allMatch(code -> code.target().isPresent());
            assertThat(v.lost()).isEmpty();
          });
      assertThat(type.values().stream().filter(v -> !v.addition()))
          .hasSize(model(type.description()).elements().size());
    }
    Run run = run(folder);
    assertThat(run.value()).isEqualTo("1");
    assertThat(run.numbers()).isEqualTo("33/33 7/7");
    assertThat(run.groups()).allMatch(g -> g.startsWith("PATH_NEVER_FOUND"));
  }

  // ---- references as in real data ------------------------------------------------------------

  static Stream<String> forms() {
    return Stream.of("address with #", "address without #", "local id");
  }

  @ParameterizedTest
  @MethodSource("forms")
  void otherFormsOfReferencesGiveTheSameResult(String form) throws IOException {
    Path folder = dataset("4.0");
    Path data = folder.resolve("roads.gml");
    String gml = text(data);
    String service =
        "https://example.org/wfs?service=WFS&amp;version=2.0.0&amp;request=GetFeature&amp;ID=";
    String changed =
        switch (form) {
          case "address with #" ->
              gml.replaceAll("href=\"#(\\w+)\"", "href=\"" + service + "$1#$1\"")
                  .replace("net:NetworkReference", "net:LinkReference");
          case "address without #" ->
              gml.replaceAll("href=\"#(\\w+)\"", "href=\"" + service + "$1\"");
          default ->
              gml.replaceAll("href=\"#(\\w+)\"", "href=\"$1\"")
                  .replaceAll("gml:id=\"(\\w+)\"", "gml:id=\"object.$1\"");
        };
    assertThat(changed).isNotEqualTo(gml);
    Files.writeString(data, changed, UTF_8);
    if (form.equals("local id")) {
      assertThat(run(folder).numbers()).isEqualTo("28/33 6/7");
      assertThat(run(folder).groups()).contains("ELEMENT_NEVER_FILLED 1", "REFERENCE_NOT_FOUND 1");
      Path description = folder.resolve("dataset-description.json");
      Files.writeString(
          description,
          text(description)
              .replace(
                  "\"via\":", "\"to\": \"net:inspireId/base:Identifier/base:localId\", \"via\":"),
          UTF_8);
    }
    complete(folder);
  }

  @Test
  void classesThatAreNotConnectedAreAHint() throws IOException {
    Path folder = dataset("5.0");
    Path data = folder.resolve("roads.gml");
    Files.writeString(
        data, text(data).replace("net:element xlink:href=\"#L", "net:element xlink:href=\"#M"));
    Run run = run(folder);
    assertThat(run.value()).isEqualTo("0.848484848484");
    assertThat(run.gaps()).contains("ELEMENT_NEVER_FILLED", "functionalRoadClass");
    assertThat(run.hints())
        .contains(
            "\"property\":\"functionalRoadClass\",\"object\":\"C1\"},"
                + "\"measured\":[{\"name\":\"references\",\"value\":5,")
        .contains("References of tn-ro:FunctionalRoadClass name no object");
  }
}
