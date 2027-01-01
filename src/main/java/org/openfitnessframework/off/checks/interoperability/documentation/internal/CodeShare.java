package org.openfitnessframework.off.checks.interoperability.documentation.internal;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.CodeCount;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.DatasetView;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.ObjectTypeView;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.ValueView;
import org.openfitnessframework.off.checks.interoperability.description.internal.CodeList;
import org.openfitnessframework.off.checks.interoperability.documentation.internal.DocumentationCheck.Share;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceWriter;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Finding;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Place;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.ShownCode;

/** Counts the codes that datasets use and those that are explained. For one run and one thread. */
public final class CodeShare {

  private final EvidenceWriter evidence;
  private long explained;
  private long all;
  private long objectsWith;
  private long objectsWithout;

  private CodeShare(EvidenceWriter evidence) {
    this.evidence = evidence;
  }

  /**
   * Counts the different codes of every element.
   *
   * @param datasets the datasets
   * @param evidence receives the gaps
   * @return the share, with the numbers of codes and of objects
   */
  public static Share of(List<DatasetView> datasets, EvidenceWriter evidence) {
    CodeShare share = new CodeShare(evidence);
    for (DatasetView dataset : datasets) {
      for (ObjectTypeView type : dataset.objectTypes()) {
        type.values().forEach(value -> share.count(type, value));
      }
    }
    Map<String, Long> details = new LinkedHashMap<>();
    details.put("explainedCodes", share.explained);
    details.put("codes", share.all);
    details.put("objectsWithExplainedCode", share.objectsWith);
    details.put("objectsWithoutExplainedCode", share.objectsWithout);
    return new Share(share.explained, share.all, details);
  }

  private void count(ObjectTypeView type, ValueView value) {
    Map<String, CodeList.Code> listed = new HashMap<>();
    value
        .element()
        .codes()
        .ifPresent(list -> list.codes().forEach(code -> listed.put(code.value(), code)));
    // a composed or linked code has no single element of its own in this object type
    String name = value.elementName().orElse(String.join("/", value.element().path()));
    Place place =
        Place.file(type.description().file()).type(type.description().source()).property(name);
    for (CodeCount code : value.codes()) {
      all++;
      CodeGap gap = gap(code, listed);
      if (gap == null) {
        explained++;
        objectsWith += code.objects();
        evidence.met();
      } else {
        objectsWithout += code.objects();
        evidence.gap(
            Finding.of(gap, place.object(code.first()))
                .codeInUse(ShownCode.of(value.element(), code.code()))
                .measured(BigDecimal.valueOf(code.objects())));
      }
    }
  }

  private static @Nullable CodeGap gap(CodeCount code, Map<String, CodeList.Code> listed) {
    if (code.target().isEmpty()) {
      return CodeGap.NO_TARGET;
    }
    CodeList.Code target = listed.get(code.target().get());
    boolean isExplained =
        target != null
            && Wording.of(
                    target.title(), target.description(), List.of(code.code(), target.value()))
                == Wording.EXPLAINS;
    return isExplained ? null : CodeGap.TARGET_NOT_EXPLAINED;
  }
}
