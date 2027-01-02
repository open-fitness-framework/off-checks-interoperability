package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Part;
import org.openfitnessframework.off.checks.interoperability.plugin.SamplePlugin;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.model.ArtifactRef;
import org.openfitnessframework.off.core.model.AssertionDefinition;
import org.openfitnessframework.off.engine.spi.CheckContext;

/** Small datasets for the tests, and what reading them gives. */
public final class Data {

  public static final String GML_START =
      "<c:C xmlns:c='urn:c' xmlns:t='urn:t' xmlns:gml='http://www.opengis.net/gml/3.2'"
          + " xmlns:xlink='http://www.w3.org/1999/xlink'"
          + " xmlns:xsi='http://www.w3.org/2001/XMLSchema-instance'>";

  private static final String[] GEOPACKAGE = {
    "PRAGMA application_id = 0x47504B47",
    "CREATE TABLE gpkg_spatial_ref_sys (srs_name TEXT, srs_id INTEGER PRIMARY KEY, organization"
        + " TEXT, organization_coordsys_id INTEGER, definition TEXT)",
    "INSERT INTO gpkg_spatial_ref_sys VALUES ('a', 7, 'epsg', 25832, ''), ('b', 4258, 'EPSG',"
        + " 4258, ''), ('c', -1, 'NONE', -1, ''), ('d', 0, 'NONE', 0, '')",
    "CREATE TABLE gpkg_contents (table_name TEXT PRIMARY KEY, data_type TEXT)",
    "CREATE TABLE gpkg_geometry_columns (table_name TEXT, column_name TEXT, srs_id INTEGER)"
  };

  private Data() {}

  /** A description with these object types and no reference system, for both formats. */
  public static void description(Path folder, String objectTypes) {
    description(folder, "", objectTypes);
  }

  /** The same with more members, each followed by a comma. */
  public static void description(Path folder, String members, String objectTypes) {
    write(
        folder.resolve("dataset-description.json"),
        """
        {
          "format": "https://open-fitness-framework.org/formats/dataset-description/0.1",
          "title": "Test", "language": "en", %s
          "namespaces": { "t": "urn:t", "gml": "http://www.opengis.net/gml/3.2",
            "xlink": "http://www.w3.org/1999/xlink" },
          "objectTypes": [ %s ]
        }
        """
            .formatted(members, objectTypes));
  }

  /** A model with these properties in the file {@code m.json}. */
  public static void model(Path folder, String properties) {
    write(
        folder.resolve("m.json"),
        """
        { "$schema": "https://json-schema.org/draft/2020-12/schema",
          "$id": "https://example.org/m", "type": "object", "properties": { %s } }
        """
            .formatted(properties));
  }

  /** An entry of the description. */
  public static String type(String file, String source, String more) {
    return "{ \"file\": \"" + file + "\", \"source\": \"" + source + "\"" + more + " }";
  }

  /** A GML collection with one member for each object. */
  public static void gml(Path file, String... objects) {
    StringBuilder text = new StringBuilder(GML_START);
    for (String object : objects) {
      text.append("\n<c:member>").append(object).append("</c:member>");
    }
    write(file, text.append("\n</c:C>").toString());
  }

  /** A GeoPackage without tables, changed by these statements. */
  public static void geoPackage(Path file, String... sql) {
    change(file, GEOPACKAGE);
    change(file, sql);
  }

  /** Runs statements in a file that exists. */
  public static void change(Path file, String... sql) {
    try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + file);
        Statement statement = connection.createStatement()) {
      for (String part : sql) {
        statement.execute(part);
      }
    } catch (SQLException e) {
      throw new IllegalStateException(e);
    }
  }

  /** The statement that lists a table with features. */
  public static String listed(String table) {
    return "INSERT INTO gpkg_contents VALUES ('" + table + "', 'features')";
  }

  /** A geometry in hexadecimal: header with a reference system, then only its type. */
  public static String geometry(int system, int type) {
    return "x'4750000%s%s01%s'".formatted(1, little(system), little(type));
  }

  /** A geometry in hexadecimal: header with a reference system, then this well-known binary. */
  public static String geometry(int system, String wkb) {
    return "x'47500001" + little(system) + wkb + "'";
  }

  /** Well-known binary of a type whose count is that of its parts. */
  public static String parts(int type, String... parts) {
    return "01" + little(type) + little(parts.length) + String.join("", parts);
  }

  /** Well-known binary of a line with two numbers for each position, the one to the east first. */
  public static String line(double... numbers) {
    return "01" + little(2) + little(numbers.length / 2) + numbers(numbers);
  }

  /** Numbers as in well-known binary. */
  public static String numbers(double... numbers) {
    StringBuilder hex = new StringBuilder();
    for (double number : numbers) {
      hex.append("%016X".formatted(Long.reverseBytes(Double.doubleToRawLongBits(number))));
    }
    return hex.toString();
  }

  public static String little(int number) {
    return "%08X".formatted(Integer.reverseBytes(number));
  }

  public static void write(Path file, String text) {
    write(file, text, StandardCharsets.UTF_8);
  }

  public static void write(Path file, String text, Charset charset) {
    write(file, text.getBytes(charset));
  }

  public static void write(Path file, byte[] bytes) {
    try {
      Files.write(file, bytes);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  public static CheckContext context(Path folder) {
    return context(
        folder,
        SamplePlugin.definition("all-located"),
        SamplePlugin.definitionBytes("all-located"),
        folder);
  }

  /** The input of a check with any definition. */
  public static CheckContext context(
      Path folder, ArtifactRef definition, byte[] document, Path output) {
    try (Stream<Path> files = Files.walk(folder)) {
      List<String> names =
          files
              .filter(Files::isRegularFile)
              .map(f -> folder.relativize(f).toString().replace('\\', '/'))
              .toList();
      return new CheckContext(
          folder,
          names,
          new JsonObject(Map.of()),
          definition,
          AssertionDefinition.read(document).value(),
          null,
          output,
          Instant.EPOCH);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  public static DataResult read(Path folder) {
    try {
      return DataReader.read(context(folder));
    } catch (IOException | InterruptedException e) {
      throw new AssertionError(e);
    }
  }

  public static List<DatasetView> views(Path folder) {
    return switch (read(folder)) {
      case ValidData valid -> valid.datasets();
      case InvalidData invalid -> throw new AssertionError(invalid.errors().toString());
    };
  }

  public static DatasetView view(Path folder) {
    return views(folder).getFirst();
  }

  public static List<DataError> errors(Path folder) {
    return read(folder) instanceof InvalidData invalid ? invalid.errors() : List.of();
  }

  public static ElementView element(ObjectTypeView type, String name) {
    return type.elements().stream().filter(e -> e.name().equals(name)).findFirst().orElseThrow();
  }

  public static ValueView value(ObjectTypeView type, String name) {
    return type.values().stream()
        .filter(v -> String.join("/", v.element().path()).equals(name))
        .findFirst()
        .orElseThrow();
  }

  /** What a check gets when it goes through an identifier. */
  public static List<String> identifiers(DatasetView view, int type, String name) {
    ObjectTypeView of = view.objectTypes().get(type);
    List<String> result = new ArrayList<>();
    try {
      view.identifiers(
          of.identifiers().indexOf(value(of, name)),
          (number, object, presence, values) -> {
            if (number == type) {
              result.add(((Part) object).text() + " " + presence + " " + values);
            }
          });
    } catch (IOException | InterruptedException e) {
      throw new AssertionError(e);
    }
    return result;
  }
}
