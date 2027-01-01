package org.openfitnessframework.off.checks.interoperability.identifier;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.DatasetView;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.Fingerprint;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.ObjectTypeView;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.Presence;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.ValueView;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceWriter;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Finding;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.FindingKind;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Part;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Place;

/**
 * Measures how many identifiers are unambiguous: main identifiers that occur once in their dataset
 * and further identifiers that occur once in their object type, divided by all identifiers with a
 * value.
 */
public final class IdentifierUniquenessCheck extends IdentifierCheck {

  private static final String SHA_256 =
      "6ade10d6731627a68a572a57662873675bee0a71e2c85726d14611707c2d4e80";

  /**
   * The most values compared in one pass. An object has one value, unless its file repeats the
   * property, so this only bounds the memory for hostile files.
   */
  static final int MAX_VALUES = 500_000;

  private enum Gap implements FindingKind {
    NOT_UNIQUE_IN_DATASET("Other objects of the dataset have the same main identifier."),
    NOT_UNIQUE_IN_TYPE("Other objects of this object type have the same further identifier.");

    private final String message;

    Gap(String message) {
      this.message = message;
    }

    @Override
    public String message() {
      return message;
    }

    @Override
    public List<Quantity> quantities() {
      return List.of(new Quantity("objectsWithSameIdentifier", "1"));
    }
  }

  private enum Hint implements FindingKind {
    IDENTIFIER_IS_ROW_NUMBER;

    @Override
    public String message() {
      return "The main identifier is only the row number of the table; such numbers often change"
          + " with every export.";
    }
  }

  private final int maxValues;

  /** Creates the check. */
  public IdentifierUniquenessCheck() {
    this(MAX_VALUES);
  }

  IdentifierUniquenessCheck(int maxValues) {
    super("identifier-uniqueness", SHA_256);
    this.maxValues = maxValues;
  }

  @Override
  Map<String, Long> measure(List<DatasetView> datasets, EvidenceWriter evidence)
      throws IOException, InterruptedException {
    for (DatasetView dataset : datasets) {
      compare(dataset, 0, evidence);
      for (ObjectTypeView type : dataset.objectTypes()) {
        if (!type.identifiers().isEmpty() && type.identifiers().getFirst().rowNumber()) {
          evidence.hint(
              Finding.of(
                  Hint.IDENTIFIER_IS_ROW_NUMBER, place(type, type.identifiers().getFirst())));
        }
      }
    }
    EvidenceWriter.Counts main = evidence.counts();
    for (DatasetView dataset : datasets) {
      int most =
          dataset.objectTypes().stream().mapToInt(t -> t.identifiers().size()).max().orElse(0);
      for (int number = 1; number < most; number++) {
        compare(dataset, number, evidence);
      }
    }
    EvidenceWriter.Counts all = evidence.counts();
    return Map.of(
        "identifiers", all.total(),
        "unique", all.met(),
        "mainIdentifiers", main.total(),
        "uniqueMainIdentifiers", main.met());
  }

  private static Place place(ObjectTypeView type, ValueView identifier) {
    return Place.file(type.description().file())
        .type(type.description().source())
        .property(identifier.name());
  }

  /** An identifier within which it must be unique: one object type, or -1 for the dataset. */
  private record Key(int type, Fingerprint value) {}

  /** An object with its identifier, which has several values if the object repeats it. */
  private record Named(int type, Part.Address object, List<Key> keys) {}

  /** Compares one identifier of every object type that has so many. */
  private void compare(DatasetView dataset, int number, EvidenceWriter evidence)
      throws IOException, InterruptedException {
    boolean isMain = number == 0;
    List<Named> objects = new ArrayList<>();
    Map<Key, Integer> occurrences = new HashMap<>();
    long[] left = {maxValues};
    dataset.identifiers(
        number,
        (type, object, presence, values) -> {
          if (presence != Presence.WITH_VALUE) {
            return;
          }
          left[0] -= values.size();
          if (values.isEmpty() || left[0] < 0) {
            evidence.notAssessable();
            return;
          }
          List<Key> keys =
              values.stream()
                  .distinct()
                  .map(v -> new Key(isMain ? -1 : type, Fingerprint.of(v)))
                  .toList();
          keys.forEach(k -> occurrences.merge(k, 1, Integer::sum));
          objects.add(new Named(type, object, keys));
        });
    for (Named named : objects) {
      int most =
          named.keys().stream().mapToInt(k -> occurrences.getOrDefault(k, 0)).max().orElse(0);
      if (most == 1) {
        evidence.met();
        continue;
      }
      ObjectTypeView type = dataset.objectTypes().get(named.type());
      Place place = place(type, type.identifiers().get(number)).object(named.object());
      evidence.gap(
          Finding.of(isMain ? Gap.NOT_UNIQUE_IN_DATASET : Gap.NOT_UNIQUE_IN_TYPE, place)
              .measured(BigDecimal.valueOf(most)));
    }
  }
}
