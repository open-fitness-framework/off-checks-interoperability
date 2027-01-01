package org.openfitnessframework.off.checks.interoperability.description.internal;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * One dataset as its description explains it. An empty value is not filled in, which is a gap and
 * no error.
 *
 * @param path the folder of the description relative to the snapshot, {@code .} for the top folder
 * @param title the title
 * @param language the language of the explanations, a tag of BCP 47
 * @param crs the address of the coordinate reference system
 * @param namespaces the address of every prefix, for XML
 * @param objectTypes the object types, in the order of the description
 */
public record Dataset(
    String path,
    Optional<String> title,
    String language,
    Optional<String> crs,
    Map<String, String> namespaces,
    List<ObjectType> objectTypes) {
  /** Copies the collections. */
  public Dataset {
    namespaces = Collections.unmodifiableMap(new LinkedHashMap<>(namespaces));
    objectTypes = List.copyOf(objectTypes);
  }

  /**
   * The file of this description.
   *
   * @return its path relative to the snapshot
   */
  public String file() {
    return path.equals(".")
        ? DescriptionReader.FILE_NAME
        : path + "/" + DescriptionReader.FILE_NAME;
  }
}
