package org.openfitnessframework.off.checks.interoperability.example;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The published files are those of the generator (PROJ-9 AC-1, AC-5, EC-4). With {@code
 * -Dexamples.write=true} the test first writes them: that is what {@code
 * scripts/generate-road-examples} does.
 */
class RoadExamplesTest {

  private static final long LARGEST_DATASET = 2_000_000;

  @Test
  void thePublishedFilesAreThoseOfTheGenerator() throws IOException {
    Map<String, byte[]> files = RoadExamples.generate();
    if (Boolean.getBoolean("examples.write")) {
      for (Map.Entry<String, byte[]> file : files.entrySet()) {
        Path path = RoadExamples.ARTIFACTS.resolve(file.getKey());
        Files.createDirectories(path.getParent());
        Files.write(path, file.getValue());
      }
    }
    files.forEach((path, content) ->
        assertThat(RoadExamples.ARTIFACTS.resolve(path))
            .as("%s: run scripts/generate-road-examples and commit the result", path)
            .hasBinaryContent(content));
    Map<String, byte[]> again = RoadExamples.generate();
    assertThat(again.keySet()).isEqualTo(files.keySet());
    files.forEach((path, content) -> assertThat(again.get(path)).as(path).isEqualTo(content));
  }

  @Test
  void everyDatasetIsCompleteAndSmall() throws IOException {
    for (String dataset : new String[] {"auria/1", "auria/2", "borea/1", "borea/2"}) {
      Path folder = RoadExamples.ROADS.resolve(dataset);
      String data = dataset.startsWith("auria") ? "auria-roads.gml" : "borea-roads.gpkg";
      try (Stream<Path> files = Files.walk(folder)) {
        Map<String, Long> sizes =
            files
                .filter(Files::isRegularFile)
                .collect(
                    java.util.stream.Collectors.toMap(
                        f -> folder.relativize(f).toString().replace('\\', '/'),
                        f -> f.toFile().length()));
        assertThat(sizes)
            .containsOnlyKeys(
                data, "dataset-description.json", "models/road-link.json", "models/road-node.json");
        assertThat(sizes.values().stream().mapToLong(Long::longValue).sum())
            .isLessThanOrEqualTo(LARGEST_DATASET);
      }
    }
  }
}
