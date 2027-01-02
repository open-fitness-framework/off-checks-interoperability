package org.openfitnessframework.off.checks.interoperability.crossing;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import org.jspecify.annotations.Nullable;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.Data;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.Position;
import org.openfitnessframework.off.checks.interoperability.example.RoadExamples;
import org.openfitnessframework.off.core.canon.Digests;
import org.openfitnessframework.off.core.json.JsonArray;
import org.openfitnessframework.off.core.json.JsonNumber;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.JsonString;
import org.openfitnessframework.off.core.json.JsonValue;
import org.openfitnessframework.off.core.json.OffJson;
import org.openfitnessframework.off.core.model.ArtifactRef;
import org.openfitnessframework.off.core.model.AssertionDefinition;
import org.openfitnessframework.off.core.model.ExecutionStatus;
import org.openfitnessframework.off.engine.spi.Check;
import org.openfitnessframework.off.engine.spi.CheckContext;
import org.openfitnessframework.off.engine.spi.CheckResult;

/**
 * Runs the checks of crossings on folders with small networks, and makes lists and networks for
 * that.
 */
final class Crossings {

  static final String LIST_ID = "https://example.org/crossings/0.1";
  static final String MODEL_ID = "https://example.org/m";

  /** A model of links whose names say nothing. */
  static final String MODEL =
      """
      { "$schema": "https://json-schema.org/draft/2020-12/schema",
        "$id": "https://example.org/m", "type": "object", "properties": {
          "p1": { "type": "string", "x-ogc-role": "id" },
          "p2": { "format": "geometry-linestring", "x-ogc-role": "primary-geometry" },
          "p3": { "type": "string", "x-ogc-role": "reference", "x-ogc-collectionId": "n" },
          "p4": { "type": "string", "x-ogc-role": "reference", "x-ogc-collectionId": "n" },
          "p5": { "type": "string", "x-ogc-role": "reference", "x-ogc-collectionId": "other" } } }
      """;

  static final String CODE_LIST = "http://example.org/codes";

  /** The same with a property that has a code list. */
  static final String CLASS_MODEL =
      MODEL.replace(
          "\"other\" } } }",
          """
          "other" },
          "p6": { "type": "string", "x-ogc-codelistUri": "http://example.org/codes", "oneOf": [
            { "const": "http://example.org/codes/high", "title": "High" },
            { "const": "http://example.org/codes/low", "title": "Low" } ] },
          "p7": { "type": "string", "x-ogc-codelistUri": "http://example.org/others",
            "enum": ["x"] } } }
          """
              .strip());

  private static final double LATITUDE = 50;
  private static final double LONGITUDE = 10;
  private static final double NORTH =
      1
          / new Position(LATITUDE, LONGITUDE).distance(new Position(LATITUDE + 1e-5, LONGITUDE))
          / 1e5;
  private static final double EAST =
      1
          / new Position(LATITUDE, LONGITUDE).distance(new Position(LATITUDE, LONGITUDE + 1e-5))
          / 1e5;

  private Crossings() {}

  /**
   * What a run gives.
   *
   * @param gaps one line for each: code, crossing, sides and distance
   * @param hints one line for each: code, place and number
   */
  record Run(
      ExecutionStatus status,
      @Nullable String value,
      Map<String, String> details,
      List<String> limitations,
      List<String> gaps,
      List<String> hints,
      String evidence) {}

  /** What the check is given besides the data. */
  record Given(String list, String model, int tolerance, int radius, String codeList) {
    static Given of(String list) {
      return new Given(list, MODEL, 5, 50, "");
    }

    Given with(int otherTolerance, int otherRadius) {
      return new Given(list, model, otherTolerance, otherRadius, codeList);
    }

    Given withModel(String other) {
      return new Given(list, other, tolerance, radius, codeList);
    }

    /** For the check of classes. */
    Given withCodeList(String address) {
      return new Given(list, model, tolerance, radius, address);
    }

    /** The published list and the published model. */
    static Given published() throws Exception {
      return new Given(
          Files.readString(RoadExamples.CROSSINGS),
          Files.readString(RoadExamples.ARTIFACTS.resolve("models/road-core/0.1/road-link.json")),
          5,
          50,
          "");
    }
  }

  /** The latitude of a place so many metres north of the origin. */
  static double latitude(double metresNorth) {
    return LATITUDE + metresNorth * NORTH;
  }

  /** The longitude of a place so many metres east of the origin. */
  static double longitude(double metresEast) {
    return LONGITUDE + metresEast * EAST;
  }

  /** A list; each crossing is its id, and its metres to the east and north of the origin. */
  static String list(Object... crossings) {
    List<String> features = new ArrayList<>();
    for (int i = 0; i < crossings.length; i += 3) {
      features.add(
          String.format(
              Locale.ROOT,
              "{\"type\":\"Feature\",\"id\":\"%s\",\"properties\":{\"title\":\"TITLE\"},"
                  + "\"geometry\":{\"type\":\"Point\",\"coordinates\":[%.9f,%.9f]}}",
              crossings[i],
              longitude(((Number) crossings[i + 1]).doubleValue()),
              latitude(((Number) crossings[i + 2]).doubleValue())));
    }
    return listOf(String.join(",", features));
  }

  static String listOf(String features) {
    return "{\"type\":\"FeatureCollection\",\"format\":"
        + "\"https://open-fitness-framework.org/formats/crossings/0.1\",\"id\":\""
        + LIST_ID
        + "\",\"title\":\"Test\",\"features\":["
        + features
        + "]}";
  }

  /** A link in GML from one place to another, in metres from the origin; "" is no node. */
  static String link(
      String id, String from, String to, double east, double north, double east2, double north2) {
    return "<t:T gml:id='"
        + id
        + "'>"
        + line(east, north, east2, north2)
        + node("a", from)
        + node("b", to)
        + "</t:T>";
  }

  static String line(double... metres) {
    StringBuilder text = new StringBuilder();
    for (int i = 0; i < metres.length; i += 2) {
      text.append(
          String.format(
              Locale.ROOT, "%.10f %.10f ", latitude(metres[i + 1]), longitude(metres[i])));
    }
    return "<t:g><gml:LineString srsName='http://www.opengis.net/def/crs/EPSG/0/4258'><gml:posList>"
        + text
        + "</gml:posList></gml:LineString></t:g>";
  }

  static String node(String element, String reference) {
    return reference.isEmpty() ? "" : "<t:" + element + " xlink:href='" + reference + "'/>";
  }

  /** A dataset of links in a folder of its own. */
  static void network(Path folder, String... links) {
    try {
      Files.createDirectories(folder);
    } catch (java.io.IOException e) {
      throw new java.io.UncheckedIOException(e);
    }
    Data.gml(folder.resolve("a.gml"), links);
    Data.write(folder.resolve("m.json"), MODEL);
    Data.description(folder, entry("a.gml", "t:T"));
  }

  static String entry(String file, String source) {
    return Data.type(
        file,
        source,
        ", \"model\": \"m.json\", \"properties\": { \"p2\": { \"from\": \"t:g\" },"
            + " \"p3\": { \"from\": \"t:a\" }, \"p4\": { \"from\": \"t:b\" } }");
  }

  /** The same with a class, where the code 1 stands for a listed one. */
  static String classEntry(String file, String source) {
    return entry(file, source)
        .replace(
            "\"t:b\" }",
            "\"t:b\" }, \"p6\": { \"from\": \"t:c\", \"codes\": { \"1\": \"high\" } }");
  }

  static Run run(Path folder, Given given) {
    try {
      byte[] list = given.list().getBytes(UTF_8);
      byte[] model = given.model().getBytes(UTF_8);
      ArtifactRef listRef = new ArtifactRef(id(list, "id", LIST_ID), Digests.sha256(list));
      ArtifactRef modelRef = new ArtifactRef(id(model, "$id", MODEL_ID), Digests.sha256(model));
      Map<String, JsonValue> parameters = new TreeMap<>();
      parameters.put("crossings", listRef.toJson());
      parameters.put("links", modelRef.toJson());
      parameters.put("searchRadiusMetres", new JsonNumber(Integer.toString(given.radius())));
      if (given.codeList().isEmpty()) {
        parameters.put("toleranceMetres", new JsonNumber(Integer.toString(given.tolerance())));
      } else {
        parameters.put("codeList", new JsonString(given.codeList()));
      }
      return run(folder, new JsonObject(parameters), Map.of(listRef, list, modelRef, model));
    } catch (Exception e) {
      throw new AssertionError(e);
    }
  }

  private static String id(byte[] document, String member, String otherwise) {
    var json = OffJson.parse(document);
    return json.isValid()
            && json.value() instanceof JsonObject object
            && object.members().get(member) instanceof JsonString id
            && id.value().startsWith("https://open-fitness")
        ? id.value()
        : otherwise;
  }

  static Run run(Path folder, JsonObject parameters, Map<ArtifactRef, byte[]> artifacts)
      throws Exception {
    Path output = Files.createTempDirectory("crossings-evidence");
    CheckResult.Measurement result = execute(folder, output, parameters, artifacts, null);
    JsonObject json = new JsonObject(Map.of());
    String evidence = "";
    if (!result.evidence().isEmpty()) {
      Path file = output.resolve(result.evidence().getFirst().path());
      evidence = Files.readString(file);
      json = (JsonObject) OffJson.parse(Files.readAllBytes(file)).value();
      Files.delete(file);
    }
    Files.delete(output);
    Map<String, String> details = new TreeMap<>();
    if (result.details() != null) {
      result.details().members().forEach((n, v) -> details.put(n, text(v)));
    }
    return new Run(
        result.status(),
        result.value() == null ? null : result.value().value(),
        details,
        result.limitations(),
        findings(json, "gaps"),
        findings(json, "hints"),
        evidence);
  }

  static CheckResult.Measurement execute(
      Path folder,
      Path output,
      JsonObject parameters,
      Map<ArtifactRef, byte[]> artifacts,
      @Nullable JsonObject configuration)
      throws Exception {
    Check check =
        parameters.members().containsKey("codeList")
            ? new ComparableCrossingClassesCheck()
            : new ConnectedCrossingsCheck();
    ArtifactRef definition = check.definitions().iterator().next();
    CheckContext data = Data.context(folder);
    try (InputStream document = Objects.requireNonNull(check.openDefinition(definition))) {
      return (CheckResult.Measurement)
          check.execute(
              new CheckContext(
                  folder,
                  data.files(),
                  parameters,
                  definition,
                  AssertionDefinition.read(document.readAllBytes()).value(),
                  configuration,
                  output,
                  data.deadline(),
                  wanted -> Optional.ofNullable(artifacts.get(wanted))));
    }
  }

  private static List<String> findings(JsonObject evidence, String name) {
    List<String> result = new ArrayList<>();
    if (!(evidence.members().get(name) instanceof JsonArray groups)) {
      return result;
    }
    for (JsonValue group : groups.elements()) {
      for (JsonValue occurrence : array(group, "occurrences")) {
        StringBuilder line = new StringBuilder(text(member(group, "code")));
        place(member(occurrence, "place"), line);
        if (((JsonObject) occurrence).members().containsKey("sides")) {
          for (JsonValue side : array(occurrence, "sides")) {
            line.append(" |");
            place(member(side, "place"), line);
            JsonValue links = ((JsonObject) side).members().get("linksInPart");
            line.append(links == null ? "" : " of " + text(links));
            JsonValue code = ((JsonObject) side).members().get("sharedCode");
            line.append(code == null ? "" : " is " + text(code));
          }
        }
        JsonValue inUse = ((JsonObject) occurrence).members().get("codeInUse");
        line.append(inUse == null ? "" : " code " + text(inUse));
        if (((JsonObject) occurrence).members().containsKey("measured")) {
          for (JsonValue measured : array(occurrence, "measured")) {
            line.append(" = ").append(text(member(measured, "value")));
          }
        }
        result.add(line.toString());
      }
    }
    return result;
  }

  private static void place(JsonValue place, StringBuilder line) {
    ((JsonObject) place)
        .members()
        .forEach((name, value) ->
            line.append(' ')
                .append(name.equals("crossing") ? text(member(value, "id")) : text(value)));
  }

  private static List<JsonValue> array(JsonValue object, String name) {
    return ((JsonArray) member(object, name)).elements();
  }

  private static JsonValue member(JsonValue object, String name) {
    return Objects.requireNonNull(((JsonObject) object).members().get(name), name);
  }

  private static String text(JsonValue value) {
    return switch (value) {
      case JsonString s -> s.value();
      case JsonNumber n -> n.text();
      default -> value.toString();
    };
  }
}
