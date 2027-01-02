package org.openfitnessframework.off.checks.interoperability.identifier;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import org.jspecify.annotations.Nullable;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.Data;
import org.openfitnessframework.off.core.json.JsonArray;
import org.openfitnessframework.off.core.json.JsonNumber;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.JsonString;
import org.openfitnessframework.off.core.json.JsonValue;
import org.openfitnessframework.off.core.json.OffJson;
import org.openfitnessframework.off.core.model.ArtifactRef;
import org.openfitnessframework.off.core.model.ExecutionStatus;
import org.openfitnessframework.off.engine.spi.Check;
import org.openfitnessframework.off.engine.spi.CheckResult;

/**
 * What a check says about a folder.
 *
 * @param status the execution status
 * @param value the value, if there is one
 * @param details the numbers of the details by name
 * @param limitations the limitations
 * @param gaps one line per listed gap: code, file, object type, property, address, number
 * @param hints the same for hints
 * @param counts total, met and not assessable
 * @param evidence the whole evidence
 */
public record Measured(
    ExecutionStatus status,
    @Nullable String value,
    Map<String, String> details,
    List<String> limitations,
    List<String> gaps,
    List<String> hints,
    String counts,
    String evidence) {

  static Measured completeness(Path folder) {
    return of(new IdentifierCompletenessCheck(), folder);
  }

  static Measured uniqueness(Path folder) {
    return of(new IdentifierUniquenessCheck(), folder);
  }

  /** Runs a check on a folder and leaves its evidence in another one. */
  public static CheckResult.Measurement run(Check check, Path folder, Path output)
      throws Exception {
    ArtifactRef definition = check.definitions().iterator().next();
    try (InputStream document = Objects.requireNonNull(check.openDefinition(definition))) {
      return (CheckResult.Measurement)
          check.execute(Data.context(folder, definition, document.readAllBytes(), output));
    }
  }

  /** Runs a check on a folder. */
  public static Measured of(Check check, Path folder) {
    try {
      Path output = Files.createTempDirectory("identifier-evidence");
      CheckResult.Measurement result = run(check, folder, output);
      Path file = output.resolve(result.evidence().getFirst().path());
      String evidence = Files.readString(file, UTF_8);
      Files.delete(file);
      Files.delete(output);
      JsonObject json = (JsonObject) OffJson.parse(evidence.getBytes(UTF_8)).value();
      Map<String, String> details = new TreeMap<>();
      if (result.details() != null) {
        result.details().members().forEach((n, v) -> details.put(n, ((JsonString) v).value()));
      }
      JsonObject counts = (JsonObject) member(json, "counts");
      return new Measured(
          result.status(),
          result.value() == null ? null : result.value().value(),
          details,
          result.limitations(),
          findings(json, "gaps"),
          findings(json, "hints"),
          text(member(counts, "total"))
              + "/"
              + text(member(counts, "met"))
              + "/"
              + text(member(counts, "notAssessable")),
          evidence);
    } catch (Exception e) {
      throw new AssertionError(e);
    }
  }

  private static JsonValue member(JsonObject object, String name) {
    return Objects.requireNonNull(object.members().get(name), name);
  }

  private static List<String> findings(JsonObject evidence, String name) throws IOException {
    List<String> result = new ArrayList<>();
    for (JsonValue g : ((JsonArray) member(evidence, name)).elements()) {
      JsonObject group = (JsonObject) g;
      for (JsonValue o : ((JsonArray) member(group, "occurrences")).elements()) {
        JsonObject occurrence = (JsonObject) o;
        StringBuilder line = new StringBuilder(text(member(group, "code")));
        ((JsonObject) member(occurrence, "place"))
            .members()
            .values()
            .forEach(v -> line.append(' ').append(text(v)));
        if (occurrence.members().get("measured") instanceof JsonArray measured) {
          line.append(" =").append(text(member((JsonObject) measured.elements().get(0), "value")));
        }
        result.add(line.toString());
      }
    }
    return result;
  }

  private static String text(JsonValue value) {
    return switch (value) {
      case JsonString s -> s.value();
      case JsonNumber n -> n.text();
      default -> value.toString();
    };
  }
}
