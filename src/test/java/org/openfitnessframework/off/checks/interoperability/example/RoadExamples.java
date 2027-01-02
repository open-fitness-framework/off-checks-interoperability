package org.openfitnessframework.off.checks.interoperability.example;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.openfitnessframework.off.checks.interoperability.plugin.PinnedDefinitions;
import org.openfitnessframework.off.core.canon.Digests;
import org.openfitnessframework.off.core.model.ArtifactRef;

/**
 * The generator of the example countries (PROJ-9): all files of the four datasets, the map, the
 * list of crossings, the index of the pinned files and the digests in the profile. It uses only
 * files of this repository. {@code scripts/generate-road-examples} writes them.
 */
public final class RoadExamples {

  /** The published files of this repository. */
  public static final Path ARTIFACTS = Path.of(System.getProperty("artifacts", "artifacts"));

  /** The folder of the four datasets. */
  public static final Path ROADS = ARTIFACTS.resolve("examples/roads");

  /** The profile. */
  public static final Path PROFILE =
      ARTIFACTS.resolve("profiles/inspire-seamless-use-roads-proposal-0.1.json");

  /** The id of the profile. */
  public static final String PROFILE_ID =
      "https://open-fitness-framework.org/profiles/inspire-seamless-use-roads-proposal/0.1";

  /** The list of the agreed crossings. */
  public static final Path CROSSINGS = ARTIFACTS.resolve("crossings/auria-borea-0.1.json");

  /** The id of the list. */
  public static final String CROSSINGS_ID =
      "https://open-fitness-framework.org/crossings/auria-borea/0.1";

  private static final String MODELS = "models/road-core/0.1/";
  private static final List<String> MODEL_FILES = List.of("road-link.json", "road-node.json");

  private RoadExamples() {}

  /**
   * Makes every generated file.
   *
   * @return the contents by path below {@code artifacts/}
   */
  static Map<String, byte[]> generate() {
    Countries countries = Countries.from(ROADS.resolve("sources"));
    Map<String, byte[]> files = new TreeMap<>();
    byte[] auria = auriaDescription();
    dataset(files, "auria/1", Auria.FILE, Auria.gml(countries.auriaWithGap()), auria);
    dataset(files, "auria/2", Auria.FILE, Auria.gml(countries.auria()), auria);
    byte[] borea = Borea.geoPackage(countries.borea());
    dataset(files, "borea/1", Borea.FILE, borea, Borea.description(null));
    dataset(files, "borea/2", Borea.FILE, borea, Borea.description("secondClass"));
    files.put("examples/roads/map.svg", RoadMap.svg(countries));

    List<ArtifactRef> models = new ArrayList<>();
    for (String model : MODEL_FILES) {
      models.add(
          new ArtifactRef(
              "https://open-fitness-framework.org/models/road-core/0.1/" + model,
              Digests.sha256(read(MODELS + model))));
    }
    List<ArtifactRef> pinned = new ArrayList<>(PinnedDefinitions.MAIN);
    pinned.addAll(models);
    byte[] profile = withDigests(new String(read(relative(PROFILE)), UTF_8), pinned);
    files.put(relative(PROFILE), profile);
    byte[] crossings = crossings();
    files.put(relative(CROSSINGS), crossings);
    List<String> entries = new ArrayList<>();
    entries.add(
        entry(new ArtifactRef(CROSSINGS_ID, Digests.sha256(crossings)), relative(CROSSINGS)));
    for (int i = 0; i < models.size(); i++) {
      entries.add(entry(models.get(i), MODELS + MODEL_FILES.get(i)));
    }
    entries.add(entry(new ArtifactRef(PROFILE_ID, Digests.sha256(profile)), relative(PROFILE)));
    files.put(
        "artifacts.json",
        ("{\n  \"artifacts\": [\n" + String.join(",\n", entries) + "\n  ]\n}\n").getBytes(UTF_8));
    return files;
  }

  private static void dataset(
      Map<String, byte[]> files, String folder, String name, byte[] data, byte[] description) {
    String path = "examples/roads/" + folder + "/";
    files.put(path + name, data);
    files.put(path + "dataset-description.json", description);
    for (String model : MODEL_FILES) {
      files.put(path + "models/" + model, read(MODELS + model));
    }
  }

  /** The ready-made description with title and file name; language and reference system fit. */
  private static byte[] auriaDescription() {
    return new String(read("descriptions/inspire-roads/gml-4.0/dataset-description.json"), UTF_8)
        .replace("\"title\": \"\",", "\"title\": \"Road network of Auria\",")
        .replace("\"roads.gml\"", "\"" + Auria.FILE + "\"")
        .getBytes(UTF_8);
  }

  /** The agreed crossings as GeoJSON, in the order of their numbers (PROJ-12 AC-2). */
  private static byte[] crossings() {
    List<String> features = new ArrayList<>();
    for (int number = 1; number <= Border.CROSSINGS.size(); number++) {
      Point place = Border.crossing(number);
      features.add(
          """
              {
                "type": "Feature",
                "id": "%d",
                "geometry": { "type": "Point", "coordinates": [%s, %s] },
                "properties": { "title": "Crossing %d" }
              }\
          """
              .formatted(number, Double.toString(place.x()), Double.toString(place.y()), number));
    }
    return """
    {
      "type": "FeatureCollection",
      "format": "https://open-fitness-framework.org/formats/crossings/0.1",
      "id": "%s",
      "title": "Agreed road crossings of Auria and Borea",
      "features": [
    %s
      ]
    }
    """
        .formatted(CROSSINGS_ID, String.join(",\n", features))
        .getBytes(UTF_8);
  }

  /** Puts the digest behind every reference to a pinned file. */
  private static byte[] withDigests(String document, List<ArtifactRef> pinned) {
    String result = document;
    for (ArtifactRef reference : pinned) {
      result =
          Pattern.compile(
                  "(\"id\": \""
                      + Pattern.quote(reference.id())
                      + "\",\\s*\"digest\": \\{\\s*\"algorithm\": \"sha-256\",\\s*\"value\": \")[^\"]*")
              .matcher(result)
              .replaceAll("$1" + Matcher.quoteReplacement(reference.digest().value()));
    }
    return result.getBytes(UTF_8);
  }

  private static String entry(ArtifactRef reference, String path) {
    return """
    {
      "id": "%s",
      "digest": { "algorithm": "sha-256", "value": "%s" },
      "path": "%s"
    }\
    """
        .formatted(reference.id(), reference.digest().value(), path)
        .indent(4)
        .stripTrailing();
  }

  private static String relative(Path file) {
    return ARTIFACTS.relativize(file).toString().replace('\\', '/');
  }

  private static byte[] read(String path) {
    try {
      return Files.readAllBytes(ARTIFACTS.resolve(path));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
