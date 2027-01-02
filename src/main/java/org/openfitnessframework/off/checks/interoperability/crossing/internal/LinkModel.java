package org.openfitnessframework.off.checks.interoperability.crossing.internal;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.LineCode;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.LineRequest;
import org.openfitnessframework.off.checks.interoperability.description.internal.CodeList;
import org.openfitnessframework.off.checks.interoperability.description.internal.Element;
import org.openfitnessframework.off.checks.interoperability.description.internal.Model;
import org.openfitnessframework.off.checks.interoperability.description.internal.PinnedModel;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Finding;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.FindingKind;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Place;
import org.openfitnessframework.off.core.model.ArtifactRef;
import org.openfitnessframework.off.engine.spi.CheckContext;

/**
 * What the model of the links says about its properties, by their roles and never by their names.
 *
 * @param request the properties to read; empty if the model cannot be used
 * @param codes the meaning of the codes of the property to compare, if the check compares one
 * @param problems why the model cannot be used; empty if it can
 */
record LinkModel(
    Optional<LineRequest> request, Optional<SharedCodes> codes, List<Finding> problems) {

  /** The limitation of a result when the model cannot be used. */
  static final String MODEL_UNUSABLE = "MODEL_UNUSABLE";

  private static final Pattern WEB = Pattern.compile("(?i)^https?://");

  private enum Problem implements FindingKind {
    NO_MODEL(
        "The file that the parameters name for this address is missing, is no valid model, or has"
            + " another address."),
    NO_LINKS(
        "The model describes no links: it needs one property with the role primary-geometry, and"
            + " exactly two properties with the role reference and the same x-ogc-collectionId."),
    NO_CODES(
        "The model has no property, or several, whose x-ogc-codelistUri is the code list that the"
            + " parameters name, or it lists no codes for it.");

    private final String message;

    Problem(String message) {
      this.message = message;
    }

    @Override
    public String code() {
      return MODEL_UNUSABLE;
    }

    @Override
    public String message() {
      return message;
    }
  }

  /**
   * Reads the model.
   *
   * @param context the input of the check
   * @param ref its address and digest
   * @param codeList the address of the code list of the property to compare, if there is one
   * @return the properties, or why the model cannot be used
   */
  static LinkModel read(CheckContext context, ArtifactRef ref, Optional<String> codeList) {
    Optional<Model> model = PinnedModel.read(context, ref);
    if (model.isEmpty()) {
      return unusable(Problem.NO_MODEL, ref);
    }
    Optional<LineRequest> request = request(model.get());
    if (request.isEmpty()) {
      return unusable(Problem.NO_LINKS, ref);
    }
    if (codeList.isEmpty()) {
      return new LinkModel(request, Optional.empty(), List.of());
    }
    List<Element> withList =
        model.get().elements().stream().filter(e -> hasCodeList(e, codeList.get())).toList();
    Optional<CodeList> codes =
        withList.size() == 1 ? withList.getFirst().codes() : Optional.empty();
    if (codes.isEmpty() || codes.get().onlyReferred()) {
      return unusable(Problem.NO_CODES, ref);
    }
    Element property = withList.getFirst();
    return new LinkModel(
        request.map(r ->
            new LineRequest(r.model(), r.geometry(), r.references(), Optional.of(property.path()))),
        Optional.of(new SharedCodes(property, codes.get())),
        List.of());
  }

  private static LinkModel unusable(Problem problem, ArtifactRef ref) {
    return new LinkModel(
        Optional.empty(), Optional.empty(), List.of(Finding.of(problem, Place.ofType(ref.id()))));
  }

  /** The class of a link by its codes. */
  LinkClass linkClass(List<LineCode> ofLink) {
    return codes.map(c -> c.of(ofLink)).orElse(LinkClass.MISSING);
  }

  /** Whether an element has codes of a list; http and https are the same address. */
  private static boolean hasCodeList(Element element, String address) {
    return element.holdsCodes()
        && element
            .codes()
            .flatMap(CodeList::vocabulary)
            .filter(v -> withoutScheme(v).equals(withoutScheme(address)))
            .isPresent();
  }

  private static String withoutScheme(String address) {
    return WEB.matcher(address).replaceFirst("//");
  }

  private static Optional<LineRequest> request(Model model) {
    List<Element> geometries =
        model.elements().stream().filter(e -> hasRole(e, "primary-geometry")).toList();
    Map<String, List<List<String>>> byCollection = new LinkedHashMap<>();
    for (Element element : model.elements()) {
      if (hasRole(element, "reference") && element.collectionId().isPresent()) {
        byCollection
            .computeIfAbsent(element.collectionId().get(), c -> new java.util.ArrayList<>())
            .add(element.path());
      }
    }
    List<List<List<String>>> pairs =
        byCollection.values().stream().filter(paths -> paths.size() == 2).toList();
    return geometries.size() == 1 && pairs.size() == 1
        ? Optional.of(
            new LineRequest(
                model.id(), geometries.getFirst().path(), pairs.getFirst(), Optional.empty()))
        : Optional.empty();
  }

  private static boolean hasRole(Element element, String role) {
    return element.role().filter(role::equals).isPresent();
  }
}
