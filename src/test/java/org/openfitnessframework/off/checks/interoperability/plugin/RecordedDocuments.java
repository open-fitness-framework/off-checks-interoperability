package org.openfitnessframework.off.checks.interoperability.plugin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.openfitnessframework.off.core.canon.Digests;
import org.openfitnessframework.off.core.json.JsonArray;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.JsonString;
import org.openfitnessframework.off.core.json.JsonValue;
import org.openfitnessframework.off.core.json.OffJson;

/**
 * Definitions, lists of crossings, profiles, core models and schemas that the preparation of a
 * release has recorded in {@code src/build/recorded-documents.json} never change their bytes
 * (PROJ-10 AC-12). Documents are found by id and version, so another file name changes nothing.
 * {@code scripts/release/pack.py} writes the record and looks into the same folders.
 */
final class RecordedDocuments {

  private static final List<String> FOLDERS =
      List.of(
          "src/main/resources/definitions",
          "artifacts/crossings",
          "artifacts/profiles",
          "artifacts/models",
          "artifacts/schemas");
  private static final Pattern VERSION_IN_ID = Pattern.compile("/([0-9]+\\.[0-9]+)(?:/|$)");
  private static final Pattern REMOVED =
      Pattern.compile("^### Removed$.*?(?=^##|\\z)", Pattern.MULTILINE | Pattern.DOTALL);

  private RecordedDocuments() {}

  /**
   * Compares a repository with its record.
   *
   * @param root the repository
   * @return one message for each recorded document that has changed or is gone
   * @throws IOException if a file cannot be read
   */
  static List<String> problems(Path root) throws IOException {
    Map<String, List<String>> digests = digests(root);
    String removed = String.join("\n", removed(Files.readString(root.resolve("CHANGELOG.md"))));
    JsonObject record = read(root.resolve("src/build/recorded-documents.json"));
    List<String> problems = new ArrayList<>();
    for (JsonValue entry :
        ((JsonArray) Objects.requireNonNull(record.members().get("documents"))).elements()) {
      JsonObject document = (JsonObject) entry;
      String id = Objects.requireNonNull(text(document, "id"));
      String key = key(id, Objects.requireNonNull(text(document, "version")));
      String recorded = key + ", recorded for release " + text(document, "recordedBy") + ", ";
      List<String> now = digests.getOrDefault(key, List.of());
      if (now.isEmpty() && !removed.contains(id)) {
        problems.add(
            recorded
                + "is gone. If that is intended, name its id under \"### Removed\" in CHANGELOG.md");
      }
      for (String digest : now) {
        if (!digest.equals(text(document, "sha256"))) {
          problems.add(
              recorded + "has changed. It never changes again: a change needs a new version");
        }
      }
    }
    return problems;
  }

  private static List<String> removed(String changelog) {
    List<String> sections = new ArrayList<>();
    Matcher matcher = REMOVED.matcher(changelog);
    while (matcher.find()) {
      sections.add(matcher.group());
    }
    return sections;
  }

  /** The digests by id and version. */
  private static Map<String, List<String>> digests(Path root) throws IOException {
    Map<String, List<String>> digests = new HashMap<>();
    for (String folder : FOLDERS) {
      try (Stream<Path> files = Files.walk(root.resolve(folder))) {
        for (Path file : files.filter(f -> f.toString().endsWith(".json")).toList()) {
          JsonObject document = read(file);
          String id = text(document, "id");
          if (id == null) {
            id = Objects.requireNonNull(text(document, "$id"), file.toString());
          }
          String version = text(document, "version");
          if (version == null) {
            Matcher inId = VERSION_IN_ID.matcher(id);
            if (!inId.find()) {
              throw new AssertionError(file + " has no version, neither as a member nor in its id");
            }
            version = inId.group(1);
          }
          digests
              .computeIfAbsent(key(id, version), k -> new ArrayList<>())
              .add(Digests.sha256(Files.readAllBytes(file)).value());
        }
      }
    }
    return digests;
  }

  private static String key(String id, String version) {
    return id + " version " + version;
  }

  private static JsonObject read(Path file) throws IOException {
    return (JsonObject) OffJson.parse(Files.readAllBytes(file)).value();
  }

  private static @Nullable String text(JsonObject object, String name) {
    return object.members().get(name) instanceof JsonString text ? text.value() : null;
  }
}
