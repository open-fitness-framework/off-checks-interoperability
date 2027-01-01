package org.openfitnessframework.off.checks.interoperability.identifier;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.DatasetView;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.ObjectTypeView;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.Presence;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.ValueView;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceWriter;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Finding;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.FindingKind;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Place;

/**
 * Measures how many objects have an identifier: the objects whose main identifier has a value,
 * divided by all objects of the described object types that have a geometry or an identifier.
 */
public final class IdentifierCompletenessCheck extends IdentifierCheck {

  private static final String SHA_256 =
      "20a5ef6d19cf91735e573f1cd9805df19c304b62e5f598be834e4fc0a89c5c70";

  private enum Gap implements FindingKind {
    IDENTIFIER_NOT_DESCRIBED("The description names no identifier for this object type."),
    IDENTIFIER_EMPTY("The identifier of this object is empty."),
    IDENTIFIER_EMPTY_WITH_REASON("The identifier of this object is empty, and the data says why.");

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
      return this == IDENTIFIER_NOT_DESCRIBED ? List.of(new Quantity("objects", "1")) : List.of();
    }
  }

  /** Creates the check. */
  public IdentifierCompletenessCheck() {
    super("identifier-completeness", SHA_256);
  }

  @Override
  Map<String, Long> measure(List<DatasetView> datasets, EvidenceWriter evidence)
      throws IOException, InterruptedException {
    for (DatasetView dataset : datasets) {
      boolean hasEmpty = false;
      for (ObjectTypeView type : dataset.objectTypes()) {
        List<ValueView> identifiers = type.identifiers();
        if (!identifiers.isEmpty()) {
          long withValue = identifiers.getFirst().counts().withValue();
          evidence.met(withValue);
          hasEmpty |= withValue < type.objects();
        } else if (type.hasGeometry() && type.objects() > 0) {
          evidence.gap(
              Finding.of(Gap.IDENTIFIER_NOT_DESCRIBED, place(type))
                  .measured(BigDecimal.valueOf(type.objects())),
              type.objects());
        }
      }
      if (hasEmpty) {
        // only now the data is read again, for the addresses
        dataset.identifiers(
            0,
            (number, object, presence, values) -> {
              if (presence != Presence.WITH_VALUE) {
                ObjectTypeView type = dataset.objectTypes().get(number);
                Gap gap =
                    presence == Presence.EMPTY
                        ? Gap.IDENTIFIER_EMPTY
                        : Gap.IDENTIFIER_EMPTY_WITH_REASON;
                String property = type.identifiers().getFirst().name();
                evidence.gap(Finding.of(gap, place(type).property(property).object(object)));
              }
            });
      }
    }
    EvidenceWriter.Counts counts = evidence.counts();
    return Map.of("objects", counts.total(), "withIdentifier", counts.met());
  }

  private static Place place(ObjectTypeView type) {
    return Place.file(type.description().file()).type(type.description().source());
  }
}
