package org.openfitnessframework.off.checks.interoperability.completeness.internal;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.DatasetView;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.Gaps;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.ObjectTypeView;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.ValueView;
import org.openfitnessframework.off.checks.interoperability.description.internal.Element;
import org.openfitnessframework.off.checks.interoperability.description.internal.Model;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceWriter;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Finding;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Part;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Place;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.ShareCheck.Share;

/** Counts mandatory values and those that are there. For one run and one thread. */
public final class MandatoryShare {

  private final EvidenceWriter evidence;
  private final Set<String> comparedFiles = new HashSet<>();
  private long present;
  private long all;
  private long completeElements;
  private long elements;

  private MandatoryShare(EvidenceWriter evidence) {
    this.evidence = evidence;
  }

  /**
   * Counts the mandatory values of all objects that are described with one of the models.
   *
   * @param models the models of the parameters
   * @param datasets the datasets, read with the gaps of the mandatory properties
   * @param evidence receives the gaps and hints
   * @return the share, with the numbers of values and of elements
   */
  public static Share of(NamedModels models, List<DatasetView> datasets, EvidenceWriter evidence) {
    Map<Model, List<ObjectTypeView>> types = new LinkedHashMap<>();
    for (Model model : models.all()) {
      types.put(model, typesOf(model, datasets));
    }
    // a model without objects never has the largest type, so all of them may be compared
    long largest =
        types.values().stream()
            .flatMap(List::stream)
            .mapToLong(ObjectTypeView::objects)
            .max()
            .orElse(0);
    MandatoryShare share = new MandatoryShare(evidence);
    types.forEach((model, of) -> share.count(model, of, largest));
    Map<String, Long> details = new LinkedHashMap<>();
    details.put("presentValues", share.present);
    details.put("mandatoryValues", share.all);
    details.put("completeElements", share.completeElements);
    details.put("mandatoryElements", share.elements);
    return new Share(share.present, share.all, details);
  }

  private static List<ObjectTypeView> typesOf(Model model, List<DatasetView> datasets) {
    return datasets.stream()
        .flatMap(dataset -> dataset.objectTypes().stream())
        .filter(t -> t.description().model().filter(m -> m.id().equals(model.id())).isPresent())
        .toList();
  }

  private void count(Model model, List<ObjectTypeView> types, long largest) {
    List<Element> mandatory = model.mandatory();
    elements += mandatory.size();
    types.forEach(type -> hints(model, type));
    List<ObjectTypeView> filled = types.stream().filter(t -> t.objects() > 0).toList();
    if (!filled.isEmpty()) {
      for (Element element : mandatory) {
        boolean isComplete = true;
        for (ObjectTypeView type : filled) {
          isComplete &= count(type, element);
        }
        completeElements += isComplete ? 1 : 0;
      }
    } else if (largest > 0 && !mandatory.isEmpty()) {
      long missing = largest * mandatory.size();
      all += missing;
      String name = model.title().orElse(model.id());
      evidence.gap(
          Finding.of(CompletenessGap.OBJECT_TYPE_MISSING, Place.ofType(name), Part.name(name))
              .measured(BigDecimal.valueOf(largest)),
          missing);
    }
  }

  /** Counts one property of one object type; whether every object has a value. */
  private boolean count(ObjectTypeView type, Element element) {
    long objects = type.objects();
    all += objects;
    Place place = place(type).property(element.name());
    Part.Name name = Part.name(element.name());
    Optional<ValueView> value =
        type.values().stream()
            .filter(v -> !v.addition() && v.element().path().equals(element.path()))
            .findFirst();
    if (value.isEmpty()) {
      whole(CompletenessGap.ELEMENT_NOT_LOCATED, place, name, objects);
      return false;
    }
    long withValue = value.get().counts().withValue();
    Gaps gaps = value.get().gaps();
    if (withValue == 0 && gaps.ambiguous().isEmpty()) {
      whole(CompletenessGap.ELEMENT_NEVER_FILLED, place, name, objects);
      return false;
    }
    present += withValue;
    evidence.met(withValue);
    each(CompletenessGap.VALUE_MISSING, place, name, gaps.empty());
    each(CompletenessGap.VALUE_MISSING_WITH_REASON, place, name, gaps.emptyWithReason());
    each(CompletenessGap.VALUE_AMBIGUOUS, place, name, gaps.ambiguous());
    return withValue == objects;
  }

  private void whole(CompletenessGap gap, Place place, Part.Name name, long objects) {
    evidence.gap(Finding.of(gap, place, name).measured(BigDecimal.valueOf(objects)), objects);
  }

  private void each(CompletenessGap gap, Place place, Part.Name name, List<Part.Address> objects) {
    objects.forEach(object -> evidence.gap(Finding.of(gap, place.object(object), name)));
  }

  private void hints(Model model, ObjectTypeView type) {
    boolean isSame = type.description().model().filter(m -> hasContentOf(model, m)).isPresent();
    Optional<String> file = type.description().modelFile();
    if (!isSame && file.isPresent() && comparedFiles.add(file.get())) {
      evidence.hint(Finding.of(CompletenessHint.MODEL_DIFFERS, Place.file(file.get())));
    }
    for (ValueView value : type.values()) {
      value
          .lost()
          .ifPresent(lost -> {
            Part.Name holder = Part.name(lost.holder());
            Place place = place(type).property(String.join("/", value.element().path()));
            evidence.hint(
                Finding.of(
                        CompletenessHint.REFERENCE_NOT_FOUND,
                        place.object(lost.first()),
                        holder,
                        holder)
                    .measured(BigDecimal.valueOf(lost.number())));
          });
    }
  }

  private static boolean hasContentOf(Model one, Model other) {
    return one.content().equals(other.content());
  }

  private static Place place(ObjectTypeView type) {
    return Place.file(type.description().file()).type(type.description().source());
  }
}
