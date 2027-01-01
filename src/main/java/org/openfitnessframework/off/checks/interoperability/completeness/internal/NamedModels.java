package org.openfitnessframework.off.checks.interoperability.completeness.internal;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.openfitnessframework.off.checks.interoperability.description.internal.Element;
import org.openfitnessframework.off.checks.interoperability.description.internal.Model;
import org.openfitnessframework.off.checks.interoperability.description.internal.ObjectType;
import org.openfitnessframework.off.checks.interoperability.description.internal.PinnedModel;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Finding;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.FindingKind;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Place;
import org.openfitnessframework.off.core.json.JsonArray;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.JsonValue;
import org.openfitnessframework.off.core.model.ArtifactRef;
import org.openfitnessframework.off.engine.spi.CheckContext;

/** The models that the parameters of the check name. They alone say what is mandatory. */
public final class NamedModels {

  /** The limitation of a result when a named file is no valid model. */
  public static final String MODEL_UNUSABLE = "MODEL_UNUSABLE";

  /** The limitation of a result when the parameters name the same model twice. */
  public static final String PARAMETERS_INVALID = "PARAMETERS_INVALID";

  private static final String PARAMETER = "models";

  private enum Problem implements FindingKind {
    MODEL_UNUSABLE(
        "The file that the parameters name for this address is missing, is no valid model, or has"
            + " another address.");

    private final String message;

    Problem(String message) {
      this.message = message;
    }

    @Override
    public String message() {
      return message;
    }
  }

  private final Map<String, Model> byId = new LinkedHashMap<>();
  private final List<Finding> unusable = new ArrayList<>();

  private NamedModels() {}

  /**
   * The references in the parameters.
   *
   * @param parameters the parameters of the statement
   * @return the references in their order; empty if an address is there twice or the parameters do
   *     not have the form that the definition demands
   */
  public static Optional<List<ArtifactRef>> references(JsonObject parameters) {
    if (!(parameters.members().get(PARAMETER) instanceof JsonArray list)
        || list.elements().isEmpty()) {
      return Optional.empty();
    }
    Map<String, ArtifactRef> references = new LinkedHashMap<>();
    for (JsonValue entry : list.elements()) {
      var reference = ArtifactRef.read(entry);
      if (!reference.isValid()
          || references.putIfAbsent(reference.value().id(), reference.value()) != null) {
        return Optional.empty();
      }
    }
    return Optional.of(List.copyOf(references.values()));
  }

  /**
   * Reads the models.
   *
   * @param context the input of the check
   * @param references the references from the parameters
   * @return the models, and what is wrong with the others
   */
  public static NamedModels read(CheckContext context, List<ArtifactRef> references) {
    NamedModels models = new NamedModels();
    for (ArtifactRef reference : references) {
      Optional<Model> model = PinnedModel.read(context, reference);
      if (model.isPresent()) {
        models.byId.put(reference.id(), model.get());
      } else {
        models.unusable.add(Finding.of(Problem.MODEL_UNUSABLE, Place.ofType(reference.id())));
      }
    }
    return models;
  }

  /**
   * The references without a usable model.
   *
   * @return one finding each
   */
  public List<Finding> unusable() {
    return List.copyOf(unusable);
  }

  /**
   * Whether a property of an object type is mandatory.
   *
   * @param type the object type
   * @param element a property as the description has it
   * @return whether the model of the parameters demands it
   */
  public boolean isMandatory(ObjectType type, Element element) {
    return type.model()
        .map(model -> byId.get(model.id()))
        .filter(m -> m.mandatory().stream().anyMatch(e -> e.path().equals(element.path())))
        .isPresent();
  }

  List<Model> all() {
    return List.copyOf(byId.values());
  }
}
