package org.example.ofe.sample;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.example.ofe.sample.dataset.internal.DataReader;
import org.example.ofe.sample.dataset.internal.DatasetView;
import org.example.ofe.sample.dataset.internal.InvalidData;
import org.example.ofe.sample.dataset.internal.ObjectTypeView;
import org.example.ofe.sample.dataset.internal.ValidData;
import org.example.ofe.sample.description.internal.Dataset;
import org.example.ofe.sample.description.internal.DescriptionReader;
import org.example.ofe.sample.description.internal.Element;
import org.example.ofe.sample.description.internal.InvalidDescription;
import org.example.ofe.sample.description.internal.ObjectType;
import org.example.ofe.sample.description.internal.ValidDescription;
import org.example.ofe.sample.evidence.internal.EvidenceLimits;
import org.example.ofe.sample.evidence.internal.EvidenceWriter;
import org.example.ofe.sample.evidence.internal.Finding;
import org.example.ofe.sample.evidence.internal.FindingKind;
import org.example.ofe.sample.evidence.internal.Place;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.JsonString;
import org.openfitnessframework.off.core.model.Outcome;
import org.openfitnessframework.off.core.value.TypedValue;
import org.openfitnessframework.off.core.value.ValueType;
import org.openfitnessframework.off.engine.spi.CheckContext;
import org.openfitnessframework.off.engine.spi.CheckResult;

/**
 * Needs the dataset description, as most checks of this plug-in do. {@code object-types} measures
 * the number of described object types, {@code all-located} tests whether every property of their
 * models has a place in the data. {@code objects} measures the number of their objects and needs
 * the data.
 */
public final class ObjectTypesCheck extends CatalogCheck {

  private static final String OBJECT_TYPES = "https://example.org/defs/sample/object-types/1.0";
  private static final String OBJECTS = "https://example.org/defs/sample/objects/1.0";
  private static final String UNIT = "http://qudt.org/vocab/unit/UNITLESS";

  /** What {@code all-located} can find. */
  private enum Kind implements FindingKind {
    NOT_LOCATED;

    @Override
    public String message() {
      return "The description does not say where this property is in the data.";
    }
  }

  /** Creates the check. */
  public ObjectTypesCheck() {}

  @Override
  public CheckResult execute(CheckContext context) throws IOException, InterruptedException {
    Optional<EvidenceLimits> limits = EvidenceLimits.read(context.configuration());
    if (limits.isEmpty()) {
      return EvidenceLimits.invalidConfiguration(context);
    }
    if (is(context.definitionRef(), OBJECTS)) {
      return switch (DataReader.read(context)) {
        case InvalidData invalid -> invalid.result(context, limits.get());
        case ValidData valid -> objects(context, valid, new EvidenceWriter(limits.get()));
      };
    }
    return switch (DescriptionReader.read(context)) {
      case InvalidDescription invalid -> invalid.result(context, limits.get());
      case ValidDescription valid ->
          is(context.definitionRef(), OBJECT_TYPES)
              ? count(valid.datasets())
              : located(context, valid.datasets(), new EvidenceWriter(limits.get()));
    };
  }

  private static CheckResult count(List<Dataset> datasets) {
    int types = datasets.stream().mapToInt(d -> d.objectTypes().size()).sum();
    return CheckResult.completed(new TypedValue(ValueType.INTEGER, Integer.toString(types), UNIT))
        .withDetails(
            new JsonObject(
                Map.of("datasets", new JsonString(Integer.toString(datasets.size())))));
  }

  private static CheckResult objects(
      CheckContext context, ValidData data, EvidenceWriter evidence) throws IOException {
    long objects = 0;
    long withValue = 0;
    for (DatasetView dataset : data.datasets()) {
      dataset.hints().forEach(h -> evidence.hint(h.finding()));
      for (ObjectTypeView type : dataset.objectTypes()) {
        objects += type.objects();
        withValue += type.values().stream().mapToLong(v -> v.counts().withValue()).sum();
      }
    }
    return CheckResult.completed(
            new TypedValue(ValueType.INTEGER, Long.toString(objects), UNIT))
        .withDetails(
            new JsonObject(Map.of("withValue", new JsonString(Long.toString(withValue)))))
        .withEvidence(List.of(evidence.write(context)));
  }

  private static CheckResult located(
      CheckContext context, List<Dataset> datasets, EvidenceWriter evidence) throws IOException {
    for (Dataset dataset : datasets) {
      for (ObjectType type : dataset.objectTypes()) {
        List<Element> missing = type.withoutLocation();
        for (Element element : type.model().map(m -> m.elements()).orElse(List.of())) {
          if (missing.contains(element)) {
            evidence.gap(
                Finding.of(
                    Kind.NOT_LOCATED,
                    Place.file(type.file()).type(type.source()).property(element.name())));
          } else {
            evidence.met();
          }
        }
      }
    }
    EvidenceWriter.Counts counts = evidence.counts();
    return CheckResult.test(counts.met() == counts.total() ? Outcome.PASSED : Outcome.FAILED)
        .withEvidence(List.of(evidence.write(context)));
  }
}
