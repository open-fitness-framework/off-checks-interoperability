package org.openfitnessframework.off.checks.interoperability.example;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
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
    return together(folder, version, version);
  }

  /** A version of each country, each in a folder with its name. */
  public static Path together(Path folder, String auria, String borea) {
    copy("auria", auria, folder.resolve("auria"));
    copy("borea", borea, folder.resolve("borea"));
    return folder;
  }

  /** The name in the data of the only link that ends at a crossing: gml:id or number. */
  public static String linkAt(String country, String version, int crossing) throws Exception {
    return network(country, version)
        .endsNear(Border.crossing(crossing), 20)
        .keySet()
        .iterator()
        .next()
        .id();
  }

  /** Whether the line of that link begins at the crossing; otherwise it ends there. */
  public static boolean beginsAt(String country, String version, int crossing) throws Exception {
    Point place = Border.crossing(crossing);
    Published.Section link =
        network(country, version).endsNear(place, 20).keySet().iterator().next();
    return Published.metres(place, link.line().getFirst()) <= 20;
  }

  /** The name in the data of the first link that ends at no crossing. */
  public static String linkInland(String country, String version) throws Exception {
    Published network = network(country, version);
    Set<Published.Section> atCrossings = new HashSet<>();
    for (Point place : Border.CROSSINGS) {
      atCrossings.addAll(network.endsNear(place, 1000).keySet());
    }
    return network.links().stream()
        .filter(link -> !atCrossings.contains(link))
        .findFirst()
        .orElseThrow()
        .id();
  }

  private static Published network(String country, String version) throws Exception {
    Path folder = published(country, version);
    return country.equals("auria")
        ? Published.gml(folder.resolve(Auria.FILE))
        : Published.geoPackage(folder.resolve(Borea.FILE));
  }
}
