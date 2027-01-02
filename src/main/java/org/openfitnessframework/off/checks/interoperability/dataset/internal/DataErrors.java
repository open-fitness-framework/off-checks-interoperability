package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Finding;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Part;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Place;

/** Collects the errors of all datasets. For one run and one thread. */
final class DataErrors {

  /** The most errors reported in one run. */
  static final int MAX = 100;

  /** A place in a description, with its position among all places of that file. */
  record Spot(String file, int order, String pointer) {}

  private record Found(int order, DataError error) {}

  private final List<Found> found = new ArrayList<>();

  /** An error in what a description says about the data. */
  void add(DataRule rule, Spot spot, Part... parts) {
    Finding finding = Finding.of(rule, Place.file(spot.file()).pointer(spot.pointer()), parts);
    OptionalInt none = OptionalInt.empty();
    found.add(
        new Found(
            spot.order(),
            new DataError(
                rule.code(), true, spot.file(), Optional.of(spot.pointer()), none, none, finding)));
  }

  /** An error of a data file. */
  void add(String file, StopReading stop) {
    Place place = Place.file(file);
    String type = stop.type();
    if (type != null) {
      place = place.type(type);
    }
    String element = stop.element();
    if (element != null) {
      place = place.property(element);
    }
    Long row = stop.row();
    if (row != null) {
      place = place.object(Part.row(row));
    }
    boolean hasPosition = stop.line() > 0;
    if (hasPosition) {
      place = place.position(stop.line(), stop.column());
    }
    found.add(
        new Found(
            0,
            new DataError(
                stop.rule().code(),
                false,
                file,
                Optional.empty(),
                hasPosition ? OptionalInt.of(stop.line()) : OptionalInt.empty(),
                hasPosition ? OptionalInt.of(stop.column()) : OptionalInt.empty(),
                Finding.of(stop.rule(), place))));
  }

  boolean isEmpty() {
    return found.isEmpty();
  }

  /** The first errors in the order of files and places. */
  InvalidData result() {
    found.sort(Comparator.comparing((Found f) -> f.error().file()).thenComparingInt(Found::order));
    boolean inFile = found.stream().anyMatch(f -> !f.error().inDescription());
    return new InvalidData(
        found.stream().limit(MAX).map(Found::error).toList(),
        found.size() > MAX,
        inFile ? InvalidData.DATASET_UNREADABLE : InvalidData.DESCRIPTION_INVALID);
  }
}
