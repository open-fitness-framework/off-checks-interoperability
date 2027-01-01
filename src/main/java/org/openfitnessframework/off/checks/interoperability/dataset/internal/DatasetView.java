package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.openfitnessframework.off.checks.interoperability.description.internal.Dataset;

/**
 * One dataset as the checks see it, whatever its format.
 *
 * @param description its description
 * @param objectTypes the described object types, in the order of the description
 * @param hints what the provider should know; a check adds them to its evidence
 * @param snapshot the folder with all datasets
 */
public record DatasetView(
    Dataset description, List<ObjectTypeView> objectTypes, List<Hint> hints, Path snapshot) {

  /** Copies the lists. */
  public DatasetView {
    objectTypes = List.copyOf(objectTypes);
    hints = List.copyOf(hints);
  }

  /**
   * Goes through one identifier of every object type that has it, in one pass. The values are read
   * from the data again and never kept. The order is the same in every run.
   *
   * @param number the position in {@link ObjectTypeView#identifiers()}: 0 for the main identifiers
   * @param visitor receives every object of these object types once
   * @throws IOException if the data cannot be read again; the check lets it pass
   * @throws InterruptedException if the check was interrupted
   */
  public void identifiers(int number, IdentifierVisitor visitor)
      throws IOException, InterruptedException {
    if (number < 0) {
      throw new IllegalArgumentException("the first identifier has the number 0");
    }
    DataErrors errors = new DataErrors();
    try (Reading reading = new Reading(snapshot, description, errors)) {
      reading.bind();
      reading.identifiers(number, visitor);
    }
    if (!errors.isEmpty()) {
      throw new IOException("the data has changed since it was read first");
    }
  }
}
