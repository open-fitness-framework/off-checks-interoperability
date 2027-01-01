package org.openfitnessframework.off.checks.interoperability.e2e;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** The published test data of INSPIRE roads with its description and the road core model. */
public final class InspireRoads {

  /** The files of the dataset, relative to its folder. */
  public static final List<String> FILES =
      List.of(
          "dataset-description.json",
          "models/road-link.json",
          "models/road-node.json",
          "roads.gml");

  /** The published files. */
  public static final Path ARTIFACTS = Path.of(System.getProperty("artifacts", "artifacts"));

  /** The two models of the road core. */
  public static final List<Path> MODELS =
      List.of(
          ARTIFACTS.resolve("models/road-core/0.1/road-link.json"),
          ARTIFACTS.resolve("models/road-core/0.1/road-node.json"));

  private InspireRoads() {}

  /**
   * Puts the dataset together as a provider does it.
   *
   * @param folder an empty folder
   * @param version the version of INSPIRE GML, {@code 4.0} or {@code 5.0}
   * @return the folder
   */
  public static Path create(Path folder, String version) {
    try {
      models(folder);
      Files.copy(
          ARTIFACTS.resolve(
              "descriptions/inspire-roads/gml-" + version + "/dataset-description.json"),
          folder.resolve("dataset-description.json"));
      Files.copy(
          ARTIFACTS.resolve("examples/inspire-roads/gml-" + version + "/roads.gml"),
          folder.resolve("roads.gml"));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return folder;
  }

  /**
   * Copies the models next to the data.
   *
   * @param folder the folder of a dataset
   * @throws IOException if that fails
   */
  public static void models(Path folder) throws IOException {
    Path models = Files.createDirectories(folder.resolve("models"));
    for (Path model : MODELS) {
      Files.copy(model, models.resolve(model.getFileName()));
    }
  }
}
