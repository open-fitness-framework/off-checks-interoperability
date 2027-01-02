package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import static java.nio.charset.StandardCharsets.ISO_8859_1;

import java.io.IOException;
import java.io.InputStream;
import java.nio.channels.ClosedByInterruptException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;

/** Recognises the format of a data file from its content, never from its name. */
final class Formats {

  private static final String SQLITE = "SQLite format 3\0";

  /** The size of the header of an SQLite file, and where it names the application. */
  private static final int SQLITE_HEADER = 100;

  private static final int APPLICATION_ID = 68;

  /** GeoPackage since version 1.2, and the two versions before. */
  private static final Set<String> GEOPACKAGE = Set.of("GPKG", "GP11", "GP10");

  private Formats() {}

  /**
   * Opens a data file.
   *
   * @param path the file
   * @param name its path relative to the snapshot
   * @param namespaces the prefixes of the description
   * @param positions what is done with the positions of geometries
   */
  static DataFile open(Path path, String name, Map<String, String> namespaces, Positions positions)
      throws StopReading, InterruptedException {
    byte[] head;
    try (InputStream in = Files.newInputStream(path)) {
      head = in.readNBytes(EncodingDetector.HEAD);
    } catch (ClosedByInterruptException e) {
      Thread.interrupted();
      throw new InterruptedException("reading was interrupted");
    } catch (IOException e) {
      throw new StopReading(DataRule.UNREADABLE, 0, 0);
    }
    String start = new String(head, ISO_8859_1);
    if (start.startsWith(SQLITE)) {
      if (head.length < SQLITE_HEADER) {
        throw new StopReading(DataRule.UNREADABLE, 0, 0);
      }
      if (GEOPACKAGE.contains(start.substring(APPLICATION_ID, APPLICATION_ID + 4))) {
        return GeoPackageFile.open(path, name, positions);
      }
    } else if (looksLikeXml(start)) {
      return new GmlFile(path, name, namespaces, positions);
    }
    throw new StopReading(DataRule.FORMAT, 0, 0);
  }

  /** Whether the first character that is no space or part of a byte order mark is {@code <}. */
  private static boolean looksLikeXml(String start) {
    return start.replaceFirst("^[\\x00\\xEF\\xBB\\xBF\\xFE\\xFF \\t\\r\\n]+", "").startsWith("<");
  }
}
