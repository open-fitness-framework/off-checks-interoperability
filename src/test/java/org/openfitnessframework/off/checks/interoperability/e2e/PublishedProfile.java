package org.openfitnessframework.off.checks.interoperability.e2e;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.openfitnessframework.off.checks.interoperability.example.RoadExamples;
import org.openfitnessframework.off.core.canon.Digests;
import org.openfitnessframework.off.core.model.ArtifactRef;

/** The profiles of this repository, as the engine and the evaluator get them. */
enum PublishedProfile {
  /** For the road network of one country (PROJ-9). */
  ROADS(RoadExamples.PROFILE_ID, RoadExamples.PROFILE),
  /** For the networks of both countries as one (PROJ-14). */
  CROSS_BORDER_ROADS(RoadExamples.CROSS_BORDER_ROADS_ID, RoadExamples.CROSS_BORDER_ROADS),
  /** For one map of both countries (PROJ-14). */
  OVERVIEW_MAP(RoadExamples.OVERVIEW_MAP_ID, RoadExamples.OVERVIEW_MAP);

  private final String id;
  private final Path file;

  PublishedProfile(String id, Path file) {
    this.id = id;
    this.file = RoadExamples.ARTIFACTS.relativize(file);
  }

  /** The document, from the folder with the pinned files that the engine gets. */
  byte[] bytes() {
    try {
      return Files.readAllBytes(CountryData.PINNED.resolve(file));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /** The reference as an order names it. */
  ArtifactRef reference() {
    return new ArtifactRef(id, Digests.sha256(bytes()));
  }
}
