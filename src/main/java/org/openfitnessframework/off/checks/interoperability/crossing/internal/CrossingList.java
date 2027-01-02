package org.openfitnessframework.off.checks.interoperability.crossing.internal;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Finding;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.FindingKind;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.ListedPoint;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Place;
import org.openfitnessframework.off.core.Violation;
import org.openfitnessframework.off.core.json.JsonArray;
import org.openfitnessframework.off.core.json.JsonLimits;
import org.openfitnessframework.off.core.json.JsonNull;
import org.openfitnessframework.off.core.json.JsonNumber;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.JsonString;
import org.openfitnessframework.off.core.json.JsonValue;
import org.openfitnessframework.off.core.json.OffJson;
import org.openfitnessframework.off.core.model.ArtifactRef;
import org.openfitnessframework.off.engine.spi.CheckContext;

/**
 * The agreed crossings, from a pinned GeoJSON file in the format {@code
 * https://open-fitness-framework.org/formats/crossings/0.1}. Its schema is {@code
 * artifacts/schemas/crossings-0.1.json}; both must accept the same files.
 *
 * @param points the crossings in the order of the list; empty if there are problems
 * @param problems what is wrong with the list, and where
 */
public record CrossingList(List<ListedPoint> points, List<Finding> problems) {

  /** The limitation of a result when the list cannot be used. */
  public static final String CROSSINGS_UNUSABLE = "CROSSINGS_UNUSABLE";

  private static final String FORMAT = "https://open-fitness-framework.org/formats/crossings/0.1";

  /** The largest file: 1 MiB. */
  static final int MAX_BYTES = 1 << 20;

  /** The most crossings. */
  static final int MAX_CROSSINGS = 1_000;

  /** A document of 1 MiB cannot have more of anything else than its size. */
  private static final JsonLimits LIMITS =
      new JsonLimits(MAX_BYTES, 64, MAX_BYTES, 1_000, MAX_BYTES, MAX_BYTES);

  /** Different sentences about the same kind of finding. */
  private enum Problem implements FindingKind {
    MISSING("The file that the parameters name for this list of crossings is missing."),
    TOO_LARGE("The list is larger than 1 MiB."),
    NO_JSON(
        "The list is no JSON in UTF-8 here, has a member twice, or is nested too deeply or has a"
            + " number that is too long."),
    COLLECTION("A list is a GeoJSON object with the type \"FeatureCollection\"."),
    FORMAT_UNKNOWN("The list must have the member format with the value \"" + FORMAT + "\"."),
    OTHER_ID("The member id of the list must be the address that the parameters name."),
    TITLE("The list must have the member title, a text that is not empty."),
    FEATURES("The list must have the member features with 1 to 1,000 crossings."),
    FEATURE("A crossing is a GeoJSON object with the type \"Feature\"."),
    FEATURE_ID(
        "A crossing must have the member id, a text of 1 to 50 letters without accents, digits,"
            + " points, underscores and hyphens."),
    FEATURE_ID_TWICE("Another crossing before this one has the same id."),
    GEOMETRY("A crossing must have the member geometry, a GeoJSON object with the type \"Point\"."),
    COORDINATES(
        "A point must have the member coordinates with exactly two numbers: the longitude from"
            + " -180 to 180, then the latitude from -90 to 90."),
    PROPERTIES("A crossing must have the member properties, an object or null."),
    FEATURE_TITLE("The title of a crossing is a text.");

    private final String message;

    Problem(String message) {
      this.message = message;
    }

    @Override
    public String code() {
      return CROSSINGS_UNUSABLE;
    }

    @Override
    public String message() {
      return message;
    }
  }

  /** Copies the lists. */
  public CrossingList {
    points = List.copyOf(points);
    problems = List.copyOf(problems);
  }

  /**
   * Reads the list.
   *
   * @param context the input of the check
   * @param ref its address and digest
   * @return the crossings, or what is wrong
   */
  public static CrossingList read(CheckContext context, ArtifactRef ref) {
    Reader reader = new Reader(Place.ofType(ref.id()));
    Optional<byte[]> bytes = context.artifact(ref);
    if (bytes.isEmpty()) {
      reader.problem(Problem.MISSING, reader.list);
    } else if (bytes.get().length > MAX_BYTES) {
      reader.problem(Problem.TOO_LARGE, reader.list);
    } else {
      reader.read(bytes.get(), ref.id());
    }
    return new CrossingList(reader.problems.isEmpty() ? reader.points : List.of(), reader.problems);
  }

  /** Reads one list and notes every problem. */
  private static final class Reader {
    private final Place list;
    private final List<ListedPoint> points = new ArrayList<>();
    private final List<Finding> problems = new ArrayList<>();
    private final Set<String> ids = new HashSet<>();

    Reader(Place list) {
      this.list = list;
    }

    private void problem(Problem problem, Place place) {
      problems.add(Finding.of(problem, place));
    }

    /** A problem with a member, or with the object around it if the member is missing. */
    private void problem(Problem problem, String pointer, JsonObject object, String name) {
      boolean isThere = object.members().containsKey(name);
      problem(problem, list.pointer(isThere ? pointer + "/" + name : pointer));
    }

    void read(byte[] bytes, String id) {
      var json = OffJson.parse(bytes, LIMITS);
      if (!json.isValid()) {
        for (Violation violation : json.violations()) {
          problem(
              Problem.NO_JSON,
              violation
                  .sourcePosition()
                  .map(p -> list.position(p.line(), p.column()))
                  .orElseGet(() -> list.pointer(violation.pointer())));
        }
        return;
      }
      if (!(json.value() instanceof JsonObject root) || !isOfType(root, "FeatureCollection")) {
        problem(Problem.COLLECTION, list.pointer(""));
        return;
      }
      if (!FORMAT.equals(text(root, "format"))) {
        problem(Problem.FORMAT_UNKNOWN, "", root, "format");
      }
      if (!id.equals(text(root, "id"))) {
        problem(Problem.OTHER_ID, "", root, "id");
      }
      String title = text(root, "title");
      if (title == null || title.isEmpty()) {
        problem(Problem.TITLE, "", root, "title");
      }
      if (!(root.members().get("features") instanceof JsonArray features)
          || features.elements().isEmpty()
          || features.elements().size() > MAX_CROSSINGS) {
        problem(Problem.FEATURES, "", root, "features");
        return;
      }
      for (int i = 0; i < features.elements().size(); i++) {
        feature(features.elements().get(i), "/features/" + i);
      }
    }

    private void feature(JsonValue value, String pointer) {
      if (!(value instanceof JsonObject feature) || !isOfType(feature, "Feature")) {
        problem(Problem.FEATURE, list.pointer(pointer));
        return;
      }
      String id = text(feature, "id");
      if (id == null || !ListedPoint.isId(id)) {
        id = null;
        problem(Problem.FEATURE_ID, pointer, feature, "id");
      } else if (!ids.add(id)) {
        problem(Problem.FEATURE_ID_TWICE, pointer, feature, "id");
      }
      JsonValue properties = feature.members().get("properties");
      if (properties instanceof JsonObject more) {
        if (more.members().containsKey("title") && text(more, "title") == null) {
          problem(Problem.FEATURE_TITLE, pointer + "/properties", more, "title");
        }
      } else if (!(properties instanceof JsonNull)) {
        problem(Problem.PROPERTIES, pointer, feature, "properties");
      }
      if (!(feature.members().get("geometry") instanceof JsonObject point)
          || !isOfType(point, "Point")) {
        problem(Problem.GEOMETRY, pointer, feature, "geometry");
        return;
      }
      double[] position = position(point.members().get("coordinates"));
      if (position.length == 0) {
        problem(Problem.COORDINATES, pointer + "/geometry", point, "coordinates");
      } else if (id != null) {
        points.add(new ListedPoint(id, position[0], position[1]));
      }
    }

    /** Longitude and latitude, or nothing. */
    private static double[] position(@Nullable JsonValue value) {
      if (value instanceof JsonArray numbers
          && numbers.elements().size() == 2
          && numbers.elements().get(0) instanceof JsonNumber first
          && numbers.elements().get(1) instanceof JsonNumber second) {
        double longitude = Double.parseDouble(first.text());
        double latitude = Double.parseDouble(second.text());
        if (ListedPoint.isPosition(longitude, latitude)) {
          return new double[] {longitude, latitude};
        }
      }
      return new double[0];
    }

    private static boolean isOfType(JsonObject object, String type) {
      return type.equals(text(object, "type"));
    }

    private static @Nullable String text(JsonObject object, String name) {
      return object.members().get(name) instanceof JsonString text ? text.value() : null;
    }
  }
}
