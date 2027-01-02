package org.openfitnessframework.off.checks.interoperability.plugin;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.openfitnessframework.off.core.canon.Digests;

/** PROJ-10 AC-12: what a release has recorded never changes; everything else may. */
class RecordedDocumentsTest {

  private static final String DEFINITION = "src/main/resources/definitions/a-0.1.json";
  private static final String PROFILE = "artifacts/profiles/p-0.1.json";
  private static final String MODEL = "artifacts/models/m/0.1/m.json";
  private static final String SCHEMA = "artifacts/schemas/s-0.1.json";
  private static final String CROSSINGS = "artifacts/crossings/c.json";

  @TempDir Path root;

  @BeforeEach
  void everythingIsRecorded() throws IOException {
    write(DEFINITION, "{\"id\": \"https://example.org/defs/a/0.1\", \"version\": \"0.1\"}");
    write(PROFILE, "{\"id\": \"https://example.org/profiles/p/0.1\", \"version\": \"0.1\"}");
    write(MODEL, "{\"$id\": \"https://example.org/models/m/0.1/m.json\"}");
    write(SCHEMA, "{\"$id\": \"https://example.org/formats/s/0.1/schema.json\"}");
    write(CROSSINGS, "{\"id\": \"https://example.org/crossings/c/0.1\"}");
    write("CHANGELOG.md", "# Changelog\n");
    write(
        "src/build/recorded-documents.json",
        "{\"documents\": ["
            + String.join(
                ",",
                entry("https://example.org/defs/a/0.1", DEFINITION),
                entry("https://example.org/profiles/p/0.1", PROFILE),
                entry("https://example.org/models/m/0.1/m.json", MODEL),
                entry("https://example.org/formats/s/0.1/schema.json", SCHEMA),
                entry("https://example.org/crossings/c/0.1", CROSSINGS))
            + "]}");
  }

  private void write(String path, String text) throws IOException {
    Path file = root.resolve(path);
    Files.createDirectories(file.getParent());
    Files.writeString(file, text);
  }

  private String entry(String id, String path) throws IOException {
    return "{\"id\": \"%s\", \"version\": \"0.1\", \"sha256\": \"%s\", \"recordedBy\": \"0.1.0\"}"
        .formatted(id, Digests.sha256(Files.readAllBytes(root.resolve(path))).value());
  }

  /** The repository itself. */
  @Test
  void nothingRecordedHasChanged() throws IOException {
    assertThat(RecordedDocuments.problems(Path.of(""))).isEmpty();
  }

  @Test
  void unchangedDocumentsPass() throws IOException {
    assertThat(RecordedDocuments.problems(root)).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {DEFINITION, PROFILE, MODEL, SCHEMA, CROSSINGS})
  void aRecordedDocumentMustNotChange(String path) throws IOException {
    write(path, Files.readString(root.resolve(path)) + "\n");
    assertThat(RecordedDocuments.problems(root))
        .singleElement()
        .asString()
        .contains("version 0.1", "recorded for release 0.1.0", "a change needs a new version");
  }

  @Test
  void anotherFileNameDoesNotHideAChange() throws IOException {
    String text = Files.readString(root.resolve(MODEL));
    Files.delete(root.resolve(MODEL));
    write("artifacts/models/other.json", text + "\n");
    assertThat(RecordedDocuments.problems(root)).singleElement().asString().contains("has changed");
  }

  @Test
  void newDocumentsAndVersionsPass() throws IOException {
    write(
        "src/main/resources/definitions/a-0.2.json",
        "{\"id\": \"https://example.org/defs/a/0.2\", \"version\": \"0.2\"}");
    assertThat(RecordedDocuments.problems(root)).isEmpty();
  }

  @Test
  void aRecordedDocumentGoesOnlyWithANoteInTheChangelog() throws IOException {
    Files.delete(root.resolve(DEFINITION));
    assertThat(RecordedDocuments.problems(root)).singleElement().asString().contains("is gone");
    write("CHANGELOG.md", "### Changed\n- https://example.org/defs/a/0.1\n");
    assertThat(RecordedDocuments.problems(root)).hasSize(1);
    write("CHANGELOG.md", "### Removed\n- https://example.org/defs/a/0.1\n\n## [0.1.0]\n");
    assertThat(RecordedDocuments.problems(root)).isEmpty();
  }
}
