package org.openfitnessframework.off.checks.interoperability.evidence.internal;

import java.util.Arrays;
import org.jspecify.annotations.Nullable;

/**
 * Where a gap or a hint is: at least one of file, object type, property and object. In a dataset
 * description or a model file it is the file with a JSON Pointer or a position. For a gap between
 * datasets it is a crossing of a list, and for a whole dataset its folder. Immutable.
 *
 * <pre>{@code
 * Place.file("data/a.gpkg").type("t").property("p").object(Part.row(7))
 * }</pre>
 */
public final class Place {

  private static final Place NOWHERE = new Place(null, null, null, null, null, null, null);

  private final @Nullable ListedPoint crossing;
  private final Part.@Nullable Name folder;
  private final Part.@Nullable Name file;
  private final Part.@Nullable Name type;
  private final Part.@Nullable Name property;
  private final Part.@Nullable Address object;
  private final @Nullable Spot spot;

  /** A place inside a JSON file. */
  private sealed interface Spot {}

  private record At(Part.Pointer pointer) implements Spot {}

  private record Position(int line, int column) implements Spot {}

  private Place(
      @Nullable ListedPoint crossing,
      Part.@Nullable Name folder,
      Part.@Nullable Name file,
      Part.@Nullable Name type,
      Part.@Nullable Name property,
      Part.@Nullable Address object,
      @Nullable Spot spot) {
    this.crossing = crossing;
    this.folder = folder;
    this.file = file;
    this.type = type;
    this.property = property;
    this.object = object;
    this.spot = spot;
  }

  /**
   * A place in a file.
   *
   * @param path the path relative to the snapshot, with {@code /}
   * @return the place
   * @throws IllegalArgumentException if the path is empty, absolute or has a {@code .}, {@code ..}
   *     or empty segment
   */
  public static Place file(String path) {
    return NOWHERE.in(path);
  }

  /**
   * The same place with a file.
   *
   * @param path the path relative to the snapshot, with {@code /}
   * @return the new place
   * @throws IllegalArgumentException as for {@link #file}
   */
  public Place in(String path) {
    if (Arrays.stream(path.split("/", -1))
        .anyMatch(s -> s.isEmpty() || s.equals(".") || s.equals(".."))) {
      throw new IllegalArgumentException("a file is a clean path relative to the snapshot");
    }
    return new Place(crossing, folder, Part.name(path), type, property, object, spot);
  }

  /**
   * A dataset, by its folder.
   *
   * @param path the folder relative to the snapshot, {@code .} for the top folder
   * @return the place
   */
  public static Place folder(String path) {
    return new Place(null, Part.name(path), null, null, null, null, null);
  }

  /**
   * A crossing between datasets, from a list that the parameters name.
   *
   * @param point the crossing
   * @return the place
   */
  public static Place crossing(ListedPoint point) {
    return new Place(point, null, null, null, null, null, null);
  }

  /**
   * A place without a file, for example in the model.
   *
   * @param name the name of the object type
   * @return the place
   */
  public static Place ofType(String name) {
    return NOWHERE.type(name);
  }

  /**
   * A place that names only a property.
   *
   * @param name the name of the property
   * @return the place
   */
  public static Place ofProperty(String name) {
    return NOWHERE.property(name);
  }

  /**
   * A place that names only an object.
   *
   * @param address the address of the object
   * @return the place
   */
  public static Place ofObject(Part.Address address) {
    return NOWHERE.object(address);
  }

  /**
   * The same place with an object type.
   *
   * @param name the name of the object type
   * @return the new place
   */
  public Place type(String name) {
    return new Place(crossing, folder, file, Part.name(name), property, object, spot);
  }

  /**
   * The same place with a property.
   *
   * @param name the name of the property
   * @return the new place
   */
  public Place property(String name) {
    return new Place(crossing, folder, file, type, Part.name(name), object, spot);
  }

  /**
   * The same place with an object.
   *
   * @param address the address of the object
   * @return the new place
   */
  public Place object(Part.Address address) {
    return new Place(crossing, folder, file, type, property, address, spot);
  }

  /**
   * The same place with a JSON Pointer into the file.
   *
   * @param pointer the JSON Pointer (RFC 6901), empty for the whole document
   * @return the new place
   */
  public Place pointer(String pointer) {
    return new Place(crossing, folder, file, type, property, object, new At(Part.pointer(pointer)));
  }

  /**
   * The same place with a position in the text of the file.
   *
   * @param line the line, from 1
   * @param column the column in characters, from 1
   * @return the new place
   */
  public Place position(int line, int column) {
    return new Place(crossing, folder, file, type, property, object, new Position(line, column));
  }

  void write(JsonOut out) throws java.io.IOException {
    out.beginObject();
    if (crossing != null) {
      out.name("crossing");
      crossing.write(out);
    }
    if (folder != null) {
      out.member("folder", folder.text());
    }
    if (file != null) {
      out.member("file", file.text());
    }
    if (type != null) {
      out.member("type", type.text());
    }
    if (property != null) {
      out.member("property", property.text());
    }
    switch (object) {
      case null -> {}
      case Part.Row row -> out.member("object", row.row());
      case Part.Id id -> out.member("object", id.text());
    }
    switch (spot) {
      case null -> {}
      case At at -> out.member("pointer", at.pointer().text());
      case Position p -> out.member("line", p.line()).member("column", p.column());
    }
    out.endObject();
  }
}
