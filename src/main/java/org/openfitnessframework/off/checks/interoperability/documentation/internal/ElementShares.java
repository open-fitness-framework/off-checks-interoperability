package org.openfitnessframework.off.checks.interoperability.documentation.internal;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.DatasetView;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.ElementView;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.Explanation;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.ObjectTypeView;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.UnnamedPart;
import org.openfitnessframework.off.checks.interoperability.description.internal.Element;
import org.openfitnessframework.off.checks.interoperability.description.internal.Kind;
import org.openfitnessframework.off.checks.interoperability.documentation.internal.DocumentationCheck.Share;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceWriter;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Finding;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Place;

/** Counts the elements of datasets and those that are explained. For one run and one thread. */
public final class ElementShares {

  /** Fewer objects with a value say nothing about whether a text holds codes. */
  private static final long OBJECTS_FOR_CODES = 100;

  private static final Set<Kind> NEVER_KEY = EnumSet.of(Kind.TEXT, Kind.TIME);
  private static final Set<Kind> WITHOUT_UNIT =
      EnumSet.of(Kind.IDENTIFIER, Kind.RELATION, Kind.CODE);
  private static final Set<String> NUMBERS = Set.of("number", "integer");

  private final EvidenceWriter evidence;
  private final boolean onlyKey;
  private long explainedKey;
  private long key;
  private long explained;
  private long all;

  private ElementShares(EvidenceWriter evidence, boolean onlyKey) {
    this.evidence = evidence;
    this.onlyKey = onlyKey;
  }

  /**
   * Counts all elements.
   *
   * @param datasets the datasets
   * @param evidence receives the gaps and hints
   * @param onlyKey whether the share and the gaps are only about key elements
   * @return the share, with the numbers of key elements and of all elements
   */
  public static Share of(List<DatasetView> datasets, EvidenceWriter evidence, boolean onlyKey) {
    ElementShares shares = new ElementShares(evidence, onlyKey);
    for (DatasetView dataset : datasets) {
      dataset.objectTypes().forEach(shares::count);
    }
    Map<String, Long> details = new LinkedHashMap<>();
    details.put("explainedKeyElements", shares.explainedKey);
    details.put("keyElements", shares.key);
    details.put("explainedElements", shares.explained);
    details.put("elements", shares.all);
    return onlyKey
        ? new Share(shares.explainedKey, shares.key, details)
        : new Share(shares.explained, shares.all, details);
  }

  private void count(ObjectTypeView type) {
    Place place = Place.file(type.description().file()).type(type.description().source());
    count(
        true,
        gap(Wording.of(type.description().title(), type.description().description(), type.names())),
        place);
    // of a property with named parts only these count
    Set<String> withParts = new HashSet<>();
    type.elements().forEach(e -> e.container().ifPresent(withParts::add));
    for (ElementView element : type.elements()) {
      for (UnnamedPart part : element.unnamed()) {
        evidence.hint(
            Finding.of(ElementHint.PARTS_NOT_DESCRIBED, place.property(part.path()))
                .measured(BigDecimal.valueOf(part.objects())));
      }
      if (!withParts.contains(element.name())) {
        count(element, place.property(element.name()));
      }
    }
  }

  private void count(ElementView element, Place place) {
    List<Kind> kinds = element.explanations().stream().map(e -> e.element().kind()).toList();
    count(!element.described() || !NEVER_KEY.containsAll(kinds), gap(element), place);
    boolean isText = element.described() && kinds.stream().allMatch(k -> k == Kind.TEXT);
    if (isText
        && element.differentValues().isPresent()
        && element.counts().withValue() >= OBJECTS_FOR_CODES) {
      evidence.hint(
          Finding.of(ElementHint.LOOKS_LIKE_CODES, place)
              .measured(BigDecimal.valueOf(element.differentValues().getAsInt())));
    }
  }

  private void count(boolean isKey, @Nullable ElementGap gap, Place place) {
    all++;
    key += isKey ? 1 : 0;
    if (gap == null) {
      explained++;
      explainedKey += isKey ? 1 : 0;
    }
    if (onlyKey && !isKey) {
      return;
    }
    if (gap == null) {
      evidence.met();
    } else {
      evidence.gap(Finding.of(gap.of(isKey), place));
    }
  }

  /** What is missing; of several explanations the one that is closest to complete counts. */
  private static @Nullable ElementGap gap(ElementView element) {
    ElementGap closest = ElementGap.NOT_DESCRIBED;
    for (Explanation explanation : element.explanations()) {
      ElementGap gap = gap(explanation);
      if (gap == null) {
        return null;
      }
      closest = gap.compareTo(closest) > 0 ? gap : closest;
    }
    return closest;
  }

  private static @Nullable ElementGap gap(Explanation explanation) {
    Element element = explanation.element();
    List<String> names = new ArrayList<>(explanation.names());
    names.add(element.name());
    names.add(String.join("/", element.path()));
    ElementGap gap = gap(Wording.of(element.title(), element.description(), names));
    boolean needsUnit =
        element.type().filter(NUMBERS::contains).isPresent()
            && !WITHOUT_UNIT.contains(element.kind());
    return gap == null && needsUnit && element.unit().isEmpty() ? ElementGap.UNIT_MISSING : gap;
  }

  private static @Nullable ElementGap gap(Wording wording) {
    return switch (wording) {
      case NOTHING -> ElementGap.NO_EXPLANATION;
      case REPEATS -> ElementGap.REPEATS_NAME;
      case EXPLAINS -> null;
    };
  }
}
