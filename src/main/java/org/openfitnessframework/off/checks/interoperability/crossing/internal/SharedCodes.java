package org.openfitnessframework.off.checks.interoperability.crossing.internal;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.LineCode;
import org.openfitnessframework.off.checks.interoperability.description.internal.CodeList;
import org.openfitnessframework.off.checks.interoperability.description.internal.Element;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.ShownCode;

/**
 * What the codes of a property mean by the pinned model. The copy of the model next to the data
 * decides nothing; of the description only the mapping of its codes counts.
 */
final class SharedCodes {

  private final Element property;

  /** The listed codes, by every way in which a description may write them. */
  private final Map<String, LinkClass.Shared> meanings = new HashMap<>();

  /**
   * The codes of a property.
   *
   * @param property the property of the pinned model, of the kind code
   * @param codes its codes
   */
  SharedCodes(Element property, CodeList codes) {
    this.property = property;
    codes
        .spellings()
        .forEach((spelling, code) ->
            meanings.put(spelling, new LinkClass.Shared(code, ShownCode.of(property, code))));
  }

  /**
   * The class of a link.
   *
   * @param codes the different codes of the link; several are none, as it is not known which counts
   */
  LinkClass of(List<LineCode> codes) {
    if (codes.size() != 1) {
      return LinkClass.MISSING;
    }
    LineCode code = codes.getFirst();
    Optional<LinkClass.Shared> shared =
        code.target()
            .map(meanings::get)
            .or(() ->
                Optional.ofNullable(meanings.get(code.code()))
                    .filter(listed -> listed.code().equals(code.code())));
    boolean isNothing =
        property.nullValue(code.code()).isPresent()
            || shared.flatMap(s -> property.nullValue(s.code())).isPresent();
    return isNothing
        ? LinkClass.MISSING
        : new LinkClass(Optional.of(ShownCode.of(property, code.code())), shared);
  }
}
