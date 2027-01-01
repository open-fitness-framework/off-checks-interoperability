package org.openfitnessframework.off.checks.interoperability.completeness.internal;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.openfitnessframework.off.checks.interoperability.completeness.MandatoryElementCompletenessCheck;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.Data;
import org.openfitnessframework.off.core.canon.Digests;
import org.openfitnessframework.off.core.json.JsonArray;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.JsonString;
import org.openfitnessframework.off.core.json.OffJson;
import org.openfitnessframework.off.core.model.ArtifactRef;
import org.openfitnessframework.off.core.model.AssertionDefinition;
import org.openfitnessframework.off.core.model.ExecutionStatus;
import org.openfitnessframework.off.engine.spi.CheckContext;
import org.openfitnessframework.off.engine.spi.CheckResult;

/** Runs the check on a folder with models that are pinned as an engine does it. */
final class Completeness {

  /**
   * What a run gives.
   *
   * @param evidence without spaces outside of texts
   */
  record Run(
      ExecutionStatus status,
      @Nullable String value,
      JsonObject details,
      List<String> limitations,
      String evidence) {

    private String detail(String name) {
      return ((JsonString) Objects.requireNonNull(details.members().get(name))).value();
    }

    /** Values that are there of all, then complete elements of all. */
    String numbers() {
      return detail("presentValues")
          + "/"
          + detail("mandatoryValues")
          + " "
          + detail("completeElements")
          + "/"
          + detail("mandatoryElements");
    }

    private String part(String from, String to) {
      return evidence.substring(evidence.indexOf(from), evidence.indexOf(to));
    }

    String gaps() {
      return part("\"gaps\":", "\"gapsOmitted\":");
    }

    String hints() {
      return part("\"hints\":", "\"hintsOmitted\":");
    }

    /** The codes of the groups with their number, in their order. */
    List<String> groups() {
      return Pattern.compile("\"code\":\"([A-Z_]+)\",\"message\":\"[^\"]*\",\"count\":(\\d+)")
          .matcher(evidence)
          .results()
          .map(m -> m.group(1) + " " + m.group(2))
          .toList();
    }
  }

  private Completeness() {}

  /** The reference and the file of a model. */
  static Map<ArtifactRef, byte[]> pinned(Path... models) {
    Map<ArtifactRef, byte[]> result = new LinkedHashMap<>();
    for (Path model : models) {
      byte[] bytes = bytes(model);
      JsonObject json = (JsonObject) OffJson.parse(bytes).value();
      String id = ((JsonString) Objects.requireNonNull(json.members().get("$id"))).value();
      result.put(new ArtifactRef(id, Digests.sha256(bytes)), bytes);
    }
    return result;
  }

  private static byte[] bytes(Path file) {
    try {
      return Files.readAllBytes(file);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  static JsonObject parameters(Iterable<ArtifactRef> models) {
    List<org.openfitnessframework.off.core.json.JsonValue> list = new java.util.ArrayList<>();
    models.forEach(ref -> list.add(ref.toJson()));
    return new JsonObject(Map.of("models", new JsonArray(list)));
  }

  static Run run(Path folder, Path output, Map<ArtifactRef, byte[]> models) {
    return run(folder, output, parameters(models.keySet()), models, null);
  }

  static Run run(
      Path folder,
      Path output,
      JsonObject parameters,
      Map<ArtifactRef, byte[]> models,
      @Nullable JsonObject configuration) {
    MandatoryElementCompletenessCheck check = new MandatoryElementCompletenessCheck();
    CheckContext data = Data.context(folder);
    ArtifactRef ref = check.definitions().iterator().next();
    try (InputStream document = Objects.requireNonNull(check.openDefinition(ref))) {
      CheckResult.Measurement result =
          (CheckResult.Measurement)
              check.execute(
                  new CheckContext(
                      folder,
                      data.files(),
                      parameters,
                      ref,
                      AssertionDefinition.read(document.readAllBytes()).value(),
                      configuration,
                      output,
                      data.deadline(),
                      wanted -> Optional.ofNullable(models.get(wanted))));
      String evidence =
          result.evidence().isEmpty()
              ? ""
              : Files.readString(output.resolve(result.evidence().getFirst().path()), UTF_8)
                  .replaceAll("\\n *", "")
                  .replace("\": ", "\":");
      return new Run(
          result.status(),
          result.value() == null ? null : result.value().value(),
          Objects.requireNonNullElse(result.details(), new JsonObject(Map.of())),
          result.limitations(),
          evidence);
    } catch (IOException | InterruptedException e) {
      throw new AssertionError(e);
    }
  }
}
