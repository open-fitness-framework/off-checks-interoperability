package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.openfitnessframework.off.checks.interoperability.description.internal.Dataset;
import org.openfitnessframework.off.checks.interoperability.description.internal.Kind;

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
   * Goes through the values of an identifier. They are read from the data again and never kept. The
   * order is the same in every run.
   *
   * @param type an object type of this dataset
   * @param value one of its values of the kind identifier
   * @param visitor receives every object once
   * @throws IOException if the data cannot be read again; the check lets it pass
   * @throws InterruptedException if the check was interrupted
   */
  public void identifiers(ObjectTypeView type, ValueView value, IdentifierVisitor visitor)
      throws IOException, InterruptedException {
    int typeNumber = objectTypes.indexOf(type);
    int valueNumber = type.values().indexOf(value);
    if (typeNumber < 0 || valueNumber < 0 || value.element().kind() != Kind.IDENTIFIER) {
      throw new IllegalArgumentException("an identifier of this dataset is expected");
    }
    DataErrors errors = new DataErrors();
    try (Reading reading = new Reading(snapshot, description, errors)) {
      reading.bind();
      reading.identifiers(typeNumber, valueNumber, visitor);
    }
    if (!errors.isEmpty()) {
      throw new IOException("the data has changed since it was read first");
    }
  }
}
