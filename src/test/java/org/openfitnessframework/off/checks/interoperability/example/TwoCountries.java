package org.openfitnessframework.off.checks.interoperability.example;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/** The published example countries for checks that need both in one dataset version (PROJ-11). */
public final class TwoCountries {

  private TwoCountries() {}

  /** The folder of a published dataset. */
  public static Path published(String country, String version) {
    return RoadExamples.ROADS.resolve(country).resolve(version);
  }

  /** Copies a published dataset into a folder, which it returns. */
  public static Path copy(String country, String version, Path to) {
    Path from = published(country, version);
    try (Stream<Path> files = Files.walk(from)) {
      for (Path file : files.filter(Files::isRegularFile).toList()) {
        Path target = to.resolve(from.relativize(file).toString());
        Files.createDirectories(target.getParent());
        Files.copy(file, target);
      }
      return to;
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /** A version of both countries, each in a folder with its name. */
  public static Path together(Path folder, String version) {
    for (String country : List.of("auria", "borea")) {
      copy(country, version, folder.resolve(country));
    }
    return folder;
  }

  /** The name in the data of the only link that ends at a crossing: gml:id or number. */
  public static String linkAt(String country, String version, int crossing) throws Exception {
    Path folder = published(country, version);
    Published network =
        country.equals("auria")
            ? Published.gml(folder.resolve(Auria.FILE))
            : Published.geoPackage(folder.resolve(Borea.FILE));
    return network.endsNear(Border.crossing(crossing), 20).keySet().iterator().next().id();
  }
}
