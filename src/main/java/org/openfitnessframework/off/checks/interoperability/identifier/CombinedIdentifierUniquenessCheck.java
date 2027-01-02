package org.openfitnessframework.off.checks.interoperability.identifier;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import org.openfitnessframework.off.checks.interoperability.InteroperabilityChecksInfo;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.DataReader;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.DatasetView;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.Fingerprint;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.InvalidData;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.ObjectTypeView;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.Presence;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.ValidData;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.ValueView;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceLimits;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceWriter;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Finding;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.FindingKind;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Part;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Place;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.ShareCheck;
import org.openfitnessframework.off.core.model.ExecutionStatus;
import org.openfitnessframework.off.engine.spi.CheckContext;
import org.openfitnessframework.off.engine.spi.CheckResult;

/**
 * Measures how many main identifiers stay unambiguous when several datasets are put together: those
 * that no object of another dataset has, divided by all main identifiers with a value (PROJ-11).
 */
public final class CombinedIdentifierUniquenessCheck extends ShareCheck {

  /** The limitation of a result when there is only one dataset. */
  public static final String SECOND_DATASET_MISSING = "SECOND_DATASET_MISSING";

  private static final String SHA_256 =
      "533eb6a635bf79fa3c6748409f1c410deb2aa8748d10f2c7ab28b7858dc5d763";

  private enum Gap implements FindingKind {
    NOT_UNIQUE_ACROSS_DATASETS(
        "Objects of the dataset in the folder {name} have the same main identifier."),
    NOT_UNIQUE_ACROSS_SEVERAL(
        "Objects of the dataset in the folder {name} and of {number} more datasets have the same"
            + " main identifier.");

    private final String message;

    Gap(String message) {
      this.message = message;
    }

    @Override
    public String code() {
      return NOT_UNIQUE_ACROSS_DATASETS.name();
    }

    @Override
    public String message() {
      return message;
    }
  }

  private enum Hint implements FindingKind {
    PREFIX_MISSING;

    @Override
    public String message() {
      return "The description gives these main identifiers no prefix, and objects of another"
          + " dataset have the same ones. If they name different things, a prefix of its own for"
          + " each dataset tells them apart.";
    }

    @Override
    public List<Quantity> quantities() {
      return List.of(new Quantity("objects", "1"));
    }
  }

  private final int maxValues;

  /** Creates the check; cheap and without side effects. */
  public CombinedIdentifierUniquenessCheck() {
    this(IdentifierUniquenessCheck.MAX_VALUES);
  }

  CombinedIdentifierUniquenessCheck(int maxValues) {
    super("combined-identifier-uniqueness", InteroperabilityChecksInfo.VERSION, SHA_256);
    this.maxValues = maxValues;
  }

  @Override
  public CheckResult execute(CheckContext context) throws IOException, InterruptedException {
    Optional<EvidenceLimits> limits = EvidenceLimits.read(context.configuration());
    if (limits.isEmpty()) {
      return EvidenceLimits.invalidConfiguration(context);
    }
    return switch (DataReader.read(context)) {
      case InvalidData invalid -> invalid.result(context, limits.get());
      case ValidData valid -> result(context, valid.datasets(), new EvidenceWriter(limits.get()));
    };
  }

  private CheckResult result(
      CheckContext context, List<DatasetView> datasets, EvidenceWriter evidence)
      throws IOException, InterruptedException {
    boolean isAlone = datasets.size() < 2;
    if (!isAlone) {
      compare(datasets, evidence);
    }
    for (DatasetView dataset : datasets) {
      dataset.hints().forEach(hint -> evidence.hint(hint.finding()));
    }
    EvidenceWriter.Counts counts = evidence.counts();
    Share share =
        new Share(
            counts.met(),
            counts.total(),
            Map.of("mainIdentifiers", counts.total(), "uniqueAcrossDatasets", counts.met()));
    return counts.total() == 0
        ? withoutValue(
            context,
            ExecutionStatus.INAPPLICABLE,
            isAlone ? SECOND_DATASET_MISSING : NOTHING_TO_ASSESS,
            share,
            evidence)
        : result(context, share, evidence);
  }

  /** An object type of one of the datasets, both by their position. */
  private record TypeOf(int dataset, int type) {}

  /** An object with its main identifier, which has several values if the object repeats it. */
  private record Named(TypeOf type, Part.Address object, List<Fingerprint> values) {}

  private void compare(List<DatasetView> datasets, EvidenceWriter evidence)
      throws IOException, InterruptedException {
    List<Named> objects = new ArrayList<>();
    Map<Fingerprint, BitSet> datasetsByValue = new HashMap<>();
    long[] left = {maxValues};
    for (int i = 0; i < datasets.size(); i++) {
      int number = i;
      // shared by all values that only this dataset has
      BitSet only = new BitSet();
      only.set(number);
      List<TypeOf> types = new ArrayList<>();
      for (int type = 0; type < datasets.get(i).objectTypes().size(); type++) {
        types.add(new TypeOf(number, type));
      }
      datasets
          .get(i)
          .identifiers(
              0,
              (type, object, presence, values) -> {
                if (presence != Presence.WITH_VALUE) {
                  return;
                }
                left[0] -= values.size();
                if (values.isEmpty() || left[0] < 0) {
                  evidence.notAssessable();
                  return;
                }
                List<Fingerprint> prints = values.stream().map(Fingerprint::of).toList();
                for (Fingerprint print : prints) {
                  BitSet known = datasetsByValue.putIfAbsent(print, only);
                  if (known != null && !known.get(number)) {
                    BitSet more = (BitSet) known.clone();
                    more.set(number);
                    datasetsByValue.put(print, more);
                  }
                }
                objects.add(new Named(types.get(type), object, prints));
              });
    }
    Map<TypeOf, Long> withoutPrefix = new TreeMap<>(ORDER);
    for (Named named : objects) {
      BitSet others = new BitSet();
      named.values().forEach(v -> others.or(datasetsByValue.getOrDefault(v, others)));
      others.clear(named.type().dataset());
      if (others.isEmpty()) {
        evidence.met();
        continue;
      }
      ObjectTypeView type = type(datasets, named.type());
      evidence.gap(gap(datasets, others, place(type).object(named.object())));
      if (!type.isMainIdentifierPrefixed()) {
        withoutPrefix.merge(named.type(), 1L, Long::sum);
      }
    }
    withoutPrefix.forEach((type, number) ->
        evidence.hint(
            Finding.of(Hint.PREFIX_MISSING, place(type(datasets, type)))
                .measured(BigDecimal.valueOf(number))));
  }

  private static final Comparator<TypeOf> ORDER =
      Comparator.comparingInt(TypeOf::dataset).thenComparingInt(TypeOf::type);

  private static ObjectTypeView type(List<DatasetView> datasets, TypeOf type) {
    return datasets.get(type.dataset()).objectTypes().get(type.type());
  }

  private static Place place(ObjectTypeView type) {
    ValueView identifier = type.identifiers().getFirst();
    return Place.file(type.description().file())
        .type(type.description().source())
        .property(identifier.name());
  }

  private static Finding gap(List<DatasetView> datasets, BitSet others, Place place) {
    Part first = Part.name(datasets.get(others.nextSetBit(0)).description().path());
    int more = others.cardinality() - 1;
    return more == 0
        ? Finding.of(Gap.NOT_UNIQUE_ACROSS_DATASETS, place, first)
        : Finding.of(Gap.NOT_UNIQUE_ACROSS_SEVERAL, place, first, Part.number(more));
  }
}
