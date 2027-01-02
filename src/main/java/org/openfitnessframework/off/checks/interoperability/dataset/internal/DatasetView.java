package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.OptionalInt;
import java.util.function.BiPredicate;
import org.openfitnessframework.off.checks.interoperability.description.internal.Dataset;
import org.openfitnessframework.off.checks.interoperability.description.internal.Element;
import org.openfitnessframework.off.checks.interoperability.description.internal.ObjectType;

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
   * The code of the reference system that the description states, recognised like those of the
   * data.
   *
   * @return the EPSG code; empty if none is stated, or if the number is no EPSG code
   */
  public OptionalInt statedSystem() {
    return description.crs().map(c -> Epsg.known(Epsg.code(c))).orElse(OptionalInt.empty());
  }

  /**
   * Goes through all geometries that are not empty, those of elements without a description too.
   * They are read from the data again and never kept. The order is the same in every run.
   *
   * @param visitor receives every geometry once
   * @throws IOException if the data cannot be read again; the check lets it pass
   * @throws InterruptedException if the check was interrupted
   */
  public void geometries(GeometryVisitor visitor) throws IOException, InterruptedException {
    again(Positions.IGNORED, reading -> reading.geometries(visitor));
  }

  /**
   * Goes through the same geometries with their positions in ETRS89. The dataset must come from
   * {@link DataReader#readWithPositions}, which finds the damaged ones. The order is the same in
   * every run.
   *
   * @param visitor receives every geometry once
   * @throws IOException if the data cannot be read again; the check lets it pass
   * @throws InterruptedException if the check was interrupted
   */
  public void positions(PositionVisitor visitor) throws IOException, InterruptedException {
    again(Positions.CONVERTED, reading -> reading.positions(visitor));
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
    again(Positions.IGNORED, reading -> reading.identifiers(number, visitor));
  }

  /**
   * Goes through all objects that a model describes as lines, with their ends in ETRS89 and the
   * names of what they connect. An object type that the description names with two prefixes is
   * handed over once. The dataset must come from {@link DataReader#readWithPositions}. The order is
   * the same in every run.
   *
   * @param request the model and its properties
   * @param visitor receives every object once
   * @throws IOException if the data cannot be read again; the check lets it pass
   * @throws InterruptedException if the check was interrupted
   */
  public void lines(LineRequest request, LineVisitor visitor)
      throws IOException, InterruptedException {
    again(
        Positions.CONVERTED,
        (type, element) -> request.references().contains(element.path()),
        reading -> reading.lines(request, visitor));
  }

  /** What is done with the data when it is read again. */
  private interface Step {
    void run(Reading reading) throws IOException, InterruptedException;
  }

  private void again(Positions positions, Step step) throws IOException, InterruptedException {
    again(positions, (type, element) -> false, step);
  }

  private void again(Positions positions, BiPredicate<ObjectType, Element> references, Step step)
      throws IOException, InterruptedException {
    DataErrors errors = new DataErrors();
    try (Reading reading =
        new Reading(snapshot, description, errors, (t, e) -> false, positions, references)) {
      reading.bind();
      step.run(reading);
    }
    if (!errors.isEmpty()) {
      throw new IOException("the data has changed since it was read first");
    }
  }
}
