package org.openfitnessframework.off.checks.interoperability.description.internal;

import java.util.Optional;
import org.openfitnessframework.off.core.json.JsonValue;
import org.openfitnessframework.off.core.model.ArtifactRef;
import org.openfitnessframework.off.engine.spi.CheckContext;

/**
 * Reads a model that the parameters of a check name, by the same rules as a model file next to the
 * data.
 */
public final class PinnedModel {

  private PinnedModel() {}

  /**
   * Reads a pinned model.
   *
   * @param context the input of the check
   * @param ref the {@code $id} of the model and the digest of its file
   * @return the model; empty if the engine does not have the file, if it is no valid model, or if
   *     its {@code $id} is another one
   */
  public static Optional<Model> read(CheckContext context, ArtifactRef ref) {
    Optional<byte[]> bytes = context.artifact(ref);
    if (bytes.isEmpty()) {
      return Optional.empty();
    }
    Errors errors = new Errors();
    JsonValue json = DescriptionReader.parse(bytes.get(), ref.id(), errors);
    ModelReader.Draft draft =
        json == null ? null : ModelReader.read(new Source(ref.id(), errors), json);
    return errors.isEmpty() && draft != null && draft.model().id().equals(ref.id())
        ? Optional.of(draft.model())
        : Optional.empty();
  }
}
