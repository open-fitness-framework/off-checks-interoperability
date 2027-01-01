package org.example.ofe.sample;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.openfitnessframework.off.core.json.JsonNumber;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.JsonString;
import org.openfitnessframework.off.core.json.JsonValue;
import org.openfitnessframework.off.core.model.ArtifactRef;
import org.openfitnessframework.off.core.model.Outcome;
import org.openfitnessframework.off.core.model.ResultReason;
import org.openfitnessframework.off.engine.spi.CheckContext;
import org.openfitnessframework.off.engine.spi.CheckResult;

/**
 * The simplest sample check: whether text files contain a word ({@code contains-word}) or every
 * word of a pinned list ({@code contains-listed-words}).
 */
public final class SampleCheck extends CatalogCheck {

  private static final String CONTAINS_WORD = "https://example.org/defs/sample/contains-word/1.0";

  /** Creates the check. */
  public SampleCheck() {}

  @Override
  public CheckResult execute(CheckContext context) throws Exception {
    List<Path> files =
        context.files().isEmpty()
            ? List.of(context.snapshot())
            : context.files().stream().map(context.snapshot()::resolve).toList();
    Set<String> found = new HashSet<>();
    for (Path file : files) {
      found.addAll(words(Files.readString(file, StandardCharsets.UTF_8)));
    }
    List<String> wanted;
    if (is(context.definitionRef(), CONTAINS_WORD)) {
      wanted = words(((JsonString) context.parameters().members().get("word")).value());
    } else {
      ArtifactRef list = ArtifactRef.read(context.parameters().members().get("wordList")).value();
      Optional<byte[]> bytes = context.artifact(list);
      if (bytes.isEmpty()) {
        return CheckResult.cantTell(ResultReason.EXECUTION_ERROR)
            .withLimitations(List.of("WORD_LIST_UNAVAILABLE"));
      }
      wanted = words(new String(bytes.get(), StandardCharsets.UTF_8));
    }
    long missing = wanted.stream().filter(w -> !found.contains(w)).count();
    Map<String, JsonValue> details = new LinkedHashMap<>();
    details.put("files", new JsonNumber(Integer.toString(files.size())));
    details.put("missing", new JsonNumber(Long.toString(missing)));
    return CheckResult.test(missing == 0 ? Outcome.PASSED : Outcome.FAILED)
        .withDetails(new JsonObject(details));
  }

  private static List<String> words(String text) {
    return Arrays.stream(text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+"))
        .filter(w -> !w.isEmpty())
        .toList();
  }
}
