package org.openfitnessframework.off.checks.interoperability.description.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.openfitnessframework.off.checks.interoperability.e2e.ParksAndTrees;

/** The published example of parks and trees in two formats (PROJ-4 AC-25). */
class ExampleTest {

  @TempDir static Path dir;
  private static List<Dataset> datasets = List.of();

  @BeforeAll
  static void readTheExample() {
    datasets = TestData.datasets(TestData.context(ParksAndTrees.create(dir), ParksAndTrees.FILES));
  }

  private static ObjectType tree(int dataset) {
    return datasets.get(dataset).objectTypes().get(1);
  }

  private static Location at(int dataset, String name) {
    return Objects.requireNonNull(tree(dataset).locations().get(List.of(name)));
  }

  @Test
  void theModelViewIsTheSameInBothFormats() {
    assertThat(datasets).extracting(Dataset::path).containsExactly("geopackage", "gml");
    List<List<Optional<Model>>> models =
        datasets.stream()
            .map(d -> d.objectTypes().stream().map(ObjectType::model).toList())
            .toList();

    assertThat(models.get(0)).isEqualTo(models.get(1));
    assertThat(models.get(0).get(0).orElseThrow().title()).contains("Park");
    assertThat(models.get(0).get(1).orElseThrow().title()).contains("Tree");
    assertThat(models.get(0).get(2)).isEmpty();
    for (Dataset dataset : datasets) {
      assertThat(dataset.objectTypes())
          .filteredOn(t -> t.model().isPresent())
          .allSatisfy(
              t -> assertThat(t.withoutLocation()).extracting(Element::name).isSubsetOf("address"));
    }
  }

  @Test
  void eachDatasetHasItsOwnNames() {
    for (ObjectType type : datasets.get(0).objectTypes()) {
      assertThat(datasets.get(1).objectTypes())
          .extracting(ObjectType::source)
          .doesNotContain(type.source());
    }
    assertThat(at(0, "treeId").from())
        .hasSize(2)
        .doesNotContainAnyElementsOf(at(1, "treeId").from());
    assertThat(at(0, "condition").linked()).isPresent();
    assertThat(at(1, "condition").linked()).isPresent();
    assertThat(tree(0).additions()).hasSize(2);
    assertThat(tree(1).additions()).hasSize(2);
  }

  @Test
  void codesOfBothStandForTheSameAndOneHasNoTarget() {
    assertThat(at(0, "species").codesWithoutTarget()).containsExactly("99");
    assertThat(at(1, "species").codesWithoutTarget()).containsExactly("unknown");
    assertThat(List.copyOf(at(0, "species").codes().values()))
        .isEqualTo(List.copyOf(at(1, "species").codes().values()));
    assertThat(List.copyOf(at(0, "condition").codes().values()))
        .isEqualTo(List.copyOf(at(1, "condition").codes().values()));
  }

  @Test
  void theExampleHasTwoModelsAndTwoDescriptions() {
    assertThat(ParksAndTrees.publishedFiles())
        .extracting(f -> ParksAndTrees.published().relativize(f).toString().replace('\\', '/'))
        .containsExactly(
            "geopackage/dataset-description.json",
            "gml/dataset-description.json",
            "models/park.json",
            "models/tree.json");
  }
}
