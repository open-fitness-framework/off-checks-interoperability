package org.openfitnessframework.off.checks.interoperability.description.internal;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.openfitnessframework.off.checks.interoperability.plugin.SamplePlugin;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.OffJson;
import org.openfitnessframework.off.core.model.AssertionDefinition;
import org.openfitnessframework.off.engine.spi.CheckContext;

/** Small snapshots for the tests of the reader. */
final class TestData {

  /** The smallest description (EC-1). */
  static final String SMALLEST =
      """
      {
        "format": "https://open-fitness-framework.org/formats/dataset-description/0.1",
        "title": "Trees",
        "language": "en",
        "objectTypes": [ { "file": "a.gpkg", "source": "tree" } ]
      }
      """;

  /** A description that uses most of the format. */
  static final String FULL =
      """
      {
        "format": "https://open-fitness-framework.org/formats/dataset-description/0.1",
        "title": "Trees",
        "language": "en",
        "crs": "http://www.opengis.net/def/crs/EPSG/0/25832",
        "namespaces": { "t": "https://example.org/t" },
        "objectTypes": [
          {
            "file": "a.gpkg",
            "source": "tree",
            "model": "tree.json",
            "properties": {
              "id": { "from": ["A", "B"], "separator": "/" },
              "species": { "from": "SP", "codes": { "QX7": "oak", "QX8": "" } },
              "state": {
                "from": "ST",
                "linked": { "file": "a.gpkg", "source": "visit", "via": "TREE" },
                "codes": { "good": 1, "bad": "2" }
              },
              "address/street": { "from": "STREET" }
            },
            "additions": {
              "SPONSOR": { "title": "Sponsor", "type": "string" }
            }
          }
        ]
      }
      """;

  /** The model of {@link #FULL}. */
  static final String MODEL =
      """
      {
        "$schema": "https://json-schema.org/draft/2020-12/schema",
        "$id": "https://example.org/models/tree",
        "title": "Tree",
        "type": "object",
        "required": ["id"],
        "properties": {
          "id": { "title": "Id", "type": "string", "x-ogc-role": "id" },
          "place": { "title": "Place", "format": "geometry-point" },
          "species": {
            "type": "string",
            "x-ogc-codelistUri": "https://example.org/trees",
            "oneOf": [
              { "const": "https://example.org/trees/oak", "title": "Oak" },
              { "const": "https://example.org/trees/beech", "title": "Beech" }
            ]
          },
          "state": { "type": "integer", "enum": [1, 2] },
          "address": {
            "type": "object",
            "properties": { "street": { "title": "Street", "type": "string" } }
          }
        }
      }
      """;

  private TestData() {}

  /** Writes files and returns the input of a check on them. */
  static CheckContext snapshot(Path folder, Map<String, String> files) {
    files.forEach((name, text) -> write(folder.resolve(name), text.getBytes(UTF_8)));
    return context(folder, List.copyOf(files.keySet()));
  }

  /** {@link #FULL} or a change of it, with its model and its data file. */
  static CheckContext full(Path folder, String description, String model) {
    return snapshot(
        folder,
        Map.of("dataset-description.json", description, "tree.json", model, "a.gpkg", "data"));
  }

  static void write(Path file, byte[] bytes) {
    try {
      Files.createDirectories(Objects.requireNonNull(file.getParent()));
      Files.write(file, bytes);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  static CheckContext context(Path snapshot, List<String> files) {
    return new CheckContext(
        snapshot,
        files,
        new JsonObject(Map.of()),
        SamplePlugin.definition("all-located"),
        AssertionDefinition.read(SamplePlugin.definitionBytes("all-located")).value(),
        null,
        snapshot,
        Instant.EPOCH);
  }

  static DescriptionResult read(CheckContext context) {
    try {
      return DescriptionReader.read(context);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  static List<DescriptionError> errors(CheckContext context) {
    return read(context) instanceof InvalidDescription invalid ? invalid.errors() : List.of();
  }

  /** The datasets; fails with the errors if there are any. */
  static List<Dataset> datasets(CheckContext context) {
    return switch (read(context)) {
      case ValidDescription valid -> valid.datasets();
      case InvalidDescription invalid -> throw new AssertionError(invalid.errors().toString());
    };
  }

  /** The object type of {@link #FULL} or a change of it. */
  static ObjectType type(Path folder, String description, String model) {
    return datasets(full(folder, description, model)).get(0).objectTypes().get(0);
  }

  static JsonObject json(String text) {
    return (JsonObject) OffJson.parse(text.getBytes(UTF_8)).value();
  }

  /** Replaces a text that must occur exactly once. */
  static String replace(String text, String old, String with) {
    int first = text.indexOf(old);
    if (first < 0 || text.indexOf(old, first + 1) >= 0) {
      throw new IllegalArgumentException("must occur exactly once: " + old);
    }
    return text.replace(old, with);
  }
}
