package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiPredicate;
import org.openfitnessframework.off.checks.interoperability.description.internal.Dataset;
import org.openfitnessframework.off.checks.interoperability.description.internal.DescriptionReader;
import org.openfitnessframework.off.checks.interoperability.description.internal.Element;
import org.openfitnessframework.off.checks.interoperability.description.internal.InvalidDescription;
import org.openfitnessframework.off.checks.interoperability.description.internal.ObjectType;
import org.openfitnessframework.off.checks.interoperability.description.internal.ValidDescription;
import org.openfitnessframework.off.engine.spi.CheckContext;

/**
 * Reads the datasets of a snapshot: first their descriptions, then the data files that these name.
 * The only way for a check to get data.
 */
public final class DataReader {

  private DataReader() {}

  /**
   * Reads all datasets of a snapshot.
   *
   * @param context the input of the check
   * @return their views, or the errors of all files
   * @throws IOException if a description cannot be read from the disk; the check lets it pass, so
   *     that the engine records {@code CHECK_FAILED}
   * @throws InterruptedException if the check was interrupted, for example at its time limit; no
   *     file stays open
   */
  public static DataResult read(CheckContext context) throws IOException, InterruptedException {
    return read(context, (type, element) -> false);
  }

  /**
   * Reads all datasets of a snapshot for a check that needs {@link DatasetView#positions}. In the
   * supported reference systems, a position that is incomplete or no finite number is an error.
   *
   * @param context the input of the check
   * @return their views, or the errors of all files
   * @throws IOException if a description cannot be read from the disk; the check lets it pass
   * @throws InterruptedException if the check was interrupted
   */
  public static DataResult readWithPositions(CheckContext context)
      throws IOException, InterruptedException {
    return read(context, (type, element) -> false, Positions.CHECKED);
  }

  /**
   * Reads all datasets of a snapshot, with the addresses of objects without a value.
   *
   * @param context the input of the check
   * @param wanted for which properties of the models the view needs these addresses
   * @return their views, or the errors of all files
   * @throws IOException if a description cannot be read from the disk; the check lets it pass
   * @throws InterruptedException if the check was interrupted
   */
  public static DataResult read(CheckContext context, BiPredicate<ObjectType, Element> wanted)
      throws IOException, InterruptedException {
    return read(context, wanted, Positions.IGNORED);
  }

  private static DataResult read(
      CheckContext context, BiPredicate<ObjectType, Element> wanted, Positions positions)
      throws IOException, InterruptedException {
    return switch (DescriptionReader.read(context)) {
      case InvalidDescription invalid ->
          new InvalidData(
              invalid.errors().stream().map(DataError::of).toList(),
              invalid.more(),
              InvalidData.DESCRIPTION_INVALID);
      case ValidDescription valid -> read(context, valid.datasets(), wanted, positions);
    };
  }

  private static DataResult read(
      CheckContext context,
      List<Dataset> datasets,
      BiPredicate<ObjectType, Element> wanted,
      Positions positions)
      throws InterruptedException {
    DataErrors errors = new DataErrors();
    List<DatasetView> views = new ArrayList<>();
    for (Dataset dataset : datasets) {
      try (Reading reading =
          new Reading(context.snapshot(), dataset, errors, wanted, positions, Optional.empty())) {
        reading.bind();
        reading.link();
        reading.count();
        if (errors.isEmpty()) {
          views.add(reading.view(context.files()));
        }
      }
    }
    return errors.isEmpty() ? new ValidData(views) : errors.result();
  }
}
