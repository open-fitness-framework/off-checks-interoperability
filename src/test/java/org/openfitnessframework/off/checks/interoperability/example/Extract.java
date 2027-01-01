package org.openfitnessframework.off.checks.interoperability.example;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.openfitnessframework.off.core.json.JsonArray;
import org.openfitnessframework.off.core.json.JsonNumber;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.JsonValue;
import org.openfitnessframework.off.core.json.OffJson;

/**
 * Reads a source extract and moves it into the sea: mirrored from east to west and placed around
 * another middle, without scaling (PROJ-9 AC-2).
 */
final class Extract {

  /** The middle of both extracts. */
  private static final Plane SOURCE = new Plane(16.1, 48.77);

  /** The middle of both countries in the North Sea. */
  static final Plane SEA = new Plane(6.95, 55.4);

  private Extract() {}

  /**
   * Reads and moves one extract.
   *
   * @param file the GeoJSON file
   * @return its links, in metres on the map {@link #SEA}
   */
  static List<Link> moved(Path file) {
    List<Link> links = new ArrayList<>();
    for (JsonValue feature : array(json(file), "features")) {
      JsonObject properties = (JsonObject) member(feature, "properties");
      JsonValue crossing = properties.members().get("crossing");
      List<Point> line = new ArrayList<>();
      for (JsonValue position : array(member(feature, "geometry"), "coordinates")) {
        List<JsonValue> numbers = ((JsonArray) position).elements();
        Point place = SOURCE.point(number(numbers.get(0)), number(numbers.get(1)));
        line.add(new Point(-place.x(), place.y()));
      }
      links.add(
          new Link(
              (int) number(member(properties, "class")),
              crossing == null ? 0 : (int) number(crossing),
              line));
    }
    return links;
  }

  private static JsonValue json(Path file) {
    try {
      return OffJson.parse(Files.readAllBytes(file)).value();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static JsonValue member(JsonValue object, String name) {
    return Objects.requireNonNull(((JsonObject) object).members().get(name), name);
  }

  private static List<JsonValue> array(JsonValue object, String name) {
    return ((JsonArray) member(object, name)).elements();
  }

  private static double number(JsonValue value) {
    return ((JsonNumber) value).bigDecimalValue().doubleValue();
  }
}
