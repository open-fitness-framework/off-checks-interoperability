package org.openfitnessframework.off.checks.interoperability.identifier;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.Data;
import org.openfitnessframework.off.checks.interoperability.example.TwoCountries;
import org.openfitnessframework.off.core.model.ExecutionStatus;

/** The rules of the check (PROJ-11 AC-12 to AC-16, EC-1, EC-2, EC-6). */
class CombinedIdentifierUniquenessCheckTest {

  private static final CombinedIdentifierUniquenessCheck CHECK =
      new CombinedIdentifierUniquenessCheck();

  @TempDir Path dir;

  /** A dataset with the tables A and B, both with the identifier N and the further one M. */
  private void dataset(String folder, String prefix, String rowsA, String rowsB) {
    Path path = dir.resolve(folder);
    try {
      Files.createDirectories(path);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    Data.geoPackage(
        path.resolve("a.gpkg"),
        "CREATE TABLE A (fid INTEGER PRIMARY KEY, N, M)",
        "CREATE TABLE B (fid INTEGER PRIMARY KEY, N, M)",
        Data.listed("A"),
        Data.listed("B"),
        "INSERT INTO A VALUES " + rowsA,
        "INSERT INTO B VALUES " + rowsB);
    String id = "\": { \"type\": \"string\", \"x-ogc-role\": \"id\"";
    String additions =
        ", \"additions\": { \"N"
            + id
            + (prefix.isEmpty() ? "" : ", \"prefix\": \"" + prefix + "\"")
            + " }, \"M"
            + id
            + " } }";
    Data.description(
        path, Data.type("a.gpkg", "A", additions) + "," + Data.type("a.gpkg", "B", additions));
  }

  private static Map<String, String> details(int all, int met) {
    return Map.of(
        "mainIdentifiers", Integer.toString(all), "uniqueAcrossDatasets", Integer.toString(met));
  }

  @Test
  void everyObjectWithAnIdentifierOfAnotherDatasetIsAGap() {
    // x twice in one and once in two; w twice in one only; 7 is a further identifier in two
    dataset("one", "", "(1, 'x', NULL), (2, 'w', NULL), (3, 'w', NULL)", "(1, ' x', NULL)");
    dataset("two", "", "(1, 'X', 'x'), (2, NULL, 'w')", "(9, 'x', NULL), (10, 'z', 'w')");

    Measured result = Measured.of(CHECK, dir);

    assertThat(result.status()).isEqualTo(ExecutionStatus.COMPLETED);
    assertThat(result.details()).isEqualTo(details(7, 4));
    assertThat(result.value()).isEqualTo("0.571428571428");
    assertThat(result.counts()).isEqualTo("7/4/0");
    assertThat(result.gaps())
        .containsExactly(
            "NOT_UNIQUE_ACROSS_DATASETS one/a.gpkg A N 1",
            "NOT_UNIQUE_ACROSS_DATASETS one/a.gpkg B N 1",
            "NOT_UNIQUE_ACROSS_DATASETS two/a.gpkg B N 9");
    assertThat(result.evidence())
        .contains("in the folder two have", "in the folder one have")
        .doesNotContain("\"x\"", "\"w\"");
  }

  /** AC-16. */
  @Test
  void numbersFromOneWithoutPrefixAreAHint() {
    dataset("one", "", "(1, 1, NULL), (2, 2, NULL), (3, 3, NULL)", "(1, 'b', NULL)");
    dataset("two", "", "(1, 1, NULL), (2, 2, NULL)", "(1, NULL, NULL)");
    Measured without = Measured.of(CHECK, dir);
    assertThat(without.counts()).isEqualTo("6/2/0");
    assertThat(without.hints())
        .containsExactly("PREFIX_MISSING one/a.gpkg A N =2", "PREFIX_MISSING two/a.gpkg A N =2");

    secondDatasetWithPrefix();
    Measured with = Measured.of(CHECK, dir);
    assertThat(with.value()).isEqualTo("1");
    assertThat(with.gaps()).isEmpty();
    assertThat(with.hints()).isEmpty();
  }

  private void secondDatasetWithPrefix() {
    try {
      Files.delete(dir.resolve("two/a.gpkg"));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    dataset("two", "two/", "(1, 1, NULL), (2, 2, NULL)", "(1, NULL, NULL)");
  }

  @Test
  void ofSeveralOtherDatasetsTheFirstIsNamed() {
    dataset("one", "", "(1, 'x', NULL)", "(1, 'a', NULL)");
    dataset("three", "", "(1, 'x', NULL)", "(1, 'b', NULL)");
    dataset("two", "", "(1, 'x', NULL)", "(1, 'a', NULL)");

    Measured result = Measured.of(CHECK, dir);

    assertThat(result.counts()).isEqualTo("6/1/0");
    assertThat(result.evidence())
        .contains("in the folder three and of 1 more datasets have")
        .contains("in the folder one and of 1 more datasets have")
        .contains("in the folder two have", "in the folder one have");
  }

  /** AC-14, also before the question whether there is anything to measure. */
  @Test
  void oneDatasetIsNotEnough() {
    dataset("one", "", "(1, 'x', NULL)", "(1, 'x', NULL)");
    for (int i = 0; i < 2; i++) {
      Measured result = Measured.of(CHECK, dir);
      assertThat(result.status()).isEqualTo(ExecutionStatus.INAPPLICABLE);
      assertThat(result.value()).isNull();
      assertThat(result.limitations()).containsExactly("SECOND_DATASET_MISSING");
      assertThat(result.details()).isEqualTo(details(0, 0));
      assertThat(result.gaps()).isEmpty();
      Data.change(dir.resolve("one/a.gpkg"), "DELETE FROM A", "DELETE FROM B");
    }
  }

  /** AC-15 and EC-1. */
  @Test
  void theExampleCountriesDoNotClashButBoreaTwiceDoes() {
    for (String version : List.of("1", "2")) {
      Path both = TwoCountries.together(dir.resolve("both" + version), version);
      Measured result = Measured.of(CHECK, both);
      assertThat(result.value()).isEqualTo("1");
      assertThat(result.hints()).noneMatch(h -> h.startsWith("PREFIX_MISSING"));
    }
    Path twice = dir.resolve("twice");
    TwoCountries.copy("borea", "1", twice.resolve("a"));
    TwoCountries.copy("borea", "1", twice.resolve("b"));
    Measured result = Measured.of(CHECK, twice);
    assertThat(result.value()).isEqualTo("0");
    assertThat(result.details()).containsEntry("uniqueAcrossDatasets", "0");
  }

  @Test
  void withoutUsableInputThereIsNoValue() {
    dataset("one", "", "(1, NULL, 'x')", "(1, NULL, NULL)");
    dataset("two", "", "(1, NULL, 'x')", "(1, NULL, NULL)");
    Measured nothing = Measured.of(CHECK, dir);
    assertThat(nothing.status()).isEqualTo(ExecutionStatus.INAPPLICABLE);
    assertThat(nothing.limitations()).containsExactly("NOTHING_TO_ASSESS");
    assertThat(nothing.details()).isEqualTo(details(0, 0));

    Data.write(dir.resolve("two/dataset-description.json"), "{}");
    Measured invalid = Measured.of(CHECK, dir);
    assertThat(invalid.status()).isEqualTo(ExecutionStatus.INCONCLUSIVE);
    assertThat(invalid.limitations()).containsExactly("DESCRIPTION_INVALID");
    assertThat(invalid.evidence()).contains("\"two/dataset-description.json\"");
  }

  @Test
  void whatCannotBeComparedIsNotAssessable() {
    dataset("one", "", "(1, x'0102', NULL), (2, 'y', NULL)", "(1, 'z', NULL)");
    dataset("two", "", "(1, 'a', NULL)", "(1, 'y', NULL)");
    assertThat(Measured.of(CHECK, dir).counts()).isEqualTo("5/2/1");
    // only three values may be compared
    assertThat(Measured.of(new CombinedIdentifierUniquenessCheck(3), dir).counts())
        .isEqualTo("5/3/2");
  }

  @Test
  void theDefinitionNamesNoDataModel() throws Exception {
    try (var document =
        Objects.requireNonNull(CHECK.openDefinition(CHECK.definitions().iterator().next()))) {
      assertThat(new String(document.readAllBytes(), UTF_8))
          .doesNotContainPattern("(?i)inspire|road|transport|auria|borea")
          .contains("WHAT COUNTS:", "WHAT IS MET:", "NOT SAID:", "SECOND_DATASET_MISSING");
    }
  }
}
