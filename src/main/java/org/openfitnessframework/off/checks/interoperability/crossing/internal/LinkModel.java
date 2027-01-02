package org.openfitnessframework.off.checks.interoperability.crossing.internal;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.LineRequest;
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
 * @param problems why the model cannot be used
 */
public record LinkModel(Optional<LineRequest> request, List<Finding> problems) {

  /** The limitation of a result when the model cannot be used. */
  public static final String MODEL_UNUSABLE = "MODEL_UNUSABLE";

  private enum Problem implements FindingKind {
    NO_MODEL(
        "The file that the parameters name for this address is missing, is no valid model, or has"
            + " another address."),
    NO_LINKS(
        "The model describes no links: it needs one property with the role primary-geometry, and"
            + " exactly two properties with the role reference and the same x-ogc-collectionId.");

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
   * @return the properties, or why the model cannot be used
   */
  public static LinkModel read(CheckContext context, ArtifactRef ref) {
    Optional<Model> model = PinnedModel.read(context, ref);
    Optional<LineRequest> request = model.flatMap(LinkModel::request);
    return new LinkModel(
        request,
        request.isPresent()
            ? List.of()
            : List.of(
                Finding.of(
                    model.isEmpty() ? Problem.NO_MODEL : Problem.NO_LINKS,
                    Place.ofType(ref.id()))));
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
        ? Optional.of(new LineRequest(model.id(), geometries.getFirst().path(), pairs.getFirst()))
        : Optional.empty();
  }

  private static boolean hasRole(Element element, String role) {
    return element.role().filter(role::equals).isPresent();
  }
}
