package org.openfitnessframework.off.checks.interoperability.example;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.openfitnessframework.off.checks.interoperability.plugin.PinnedDefinitions;
import org.openfitnessframework.off.core.Validation;
import org.openfitnessframework.off.core.canon.Digests;
import org.openfitnessframework.off.core.canon.Jcs;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.model.ArtifactRef;
import org.openfitnessframework.off.core.model.FitnessProfile;
import org.openfitnessframework.off.core.model.Requirement;
import org.openfitnessframework.off.core.model.Statement;
import org.openfitnessframework.off.core.resolve.ArtifactResolver;
import org.openfitnessframework.off.core.resolve.LocalDirectoryResolver;

/** The two profiles for Auria and Borea together (PROJ-14 AC-1 to AC-5). */
class CrossBorderProfilesTest {

  private static final Map<String, String> DEFINITIONS =
      Map.of(
          "common-reference-system", "common-reference-system",
          "identifiers-unique-together", "combined-identifier-uniqueness",
          "crossings-connected", "connected-crossings",
          "classes-comparable", "comparable-crossing-classes");

  private static final Map<String, String> SOURCES =
      Map.of(
          "common-reference-system", "Source: Article 7(1)(a)",
          "identifiers-unique-together", "Source: Article 7(1)(b)",
          "crossings-connected", "Source: combined and cross-border use",
          "classes-comparable", "Source: Article 7(1)(c)");

  /** What is different in the two. */
  enum Profile {
    ROADS(
        RoadExamples.CROSS_BORDER_ROADS,
        RoadExamples.CROSS_BORDER_ROADS_ID,
        "INSPIRE Seamless Use – Cross-Border Roads (proposal), example Auria–Borea",
        "{\"operator\":\"eq\",\"value\":\"1\"}"),
    MAP(
        RoadExamples.OVERVIEW_MAP,
        RoadExamples.OVERVIEW_MAP_ID,
        "Cross-Border Overview Map of Roads (proposal), example Auria–Borea",
        "{\"operator\":\"gte\",\"value\":\"0.9\"}");

    final Path file;
    final String id;
    final String title;
    final String atCrossings;

    Profile(Path file, String id, String title, String atCrossings) {
      this.file = file;
      this.id = id;
      this.title = title;
      this.atCrossings = atCrossings;
    }

    FitnessProfile read() throws IOException {
      Validation<FitnessProfile> read = FitnessProfile.read(Files.readAllBytes(file));
      assertThat(read.violations()).isEmpty();
      return read.value();
    }
  }

  private static String json(JsonObject object) {
    return new String(Jcs.write(object).value(), UTF_8);
  }

  private static String reference(String id, Path file) throws IOException {
    return json(new ArtifactRef(id, Digests.sha256(Files.readAllBytes(file))).toJson());
  }

  /** The parameters with the digests of the files as they are (AC-5). */
  private static String parameters(String requirement) throws IOException {
    String pinned =
        "\"crossings\":"
            + reference(RoadExamples.CROSSINGS_ID, RoadExamples.CROSSINGS)
            + ",\"links\":"
            + reference(
                "https://open-fitness-framework.org/models/road-core/0.1/road-link.json",
                RoadExamples.ARTIFACTS.resolve("models/road-core/0.1/road-link.json"))
            + ",\"searchRadiusMetres\":50";
    return switch (requirement) {
      case "crossings-connected" -> "{" + pinned + ",\"toleranceMetres\":5}";
      case "classes-comparable" ->
          "{\"codeList\":\"http://inspire.ec.europa.eu/codelist/FunctionalRoadClassValue\","
              + pinned
              + "}";
      default -> "{}";
    };
  }

  @ParameterizedTest
  @EnumSource
  void eachHasTheFourRequirementsWithItsLimits(Profile profile) throws IOException {
    FitnessProfile read = profile.read();
    assertThat(read.id()).isEqualTo(profile.id);
    assertThat(read.version()).isEqualTo("0.1");
    assertThat(read.name()).isEqualTo(profile.title);
    assertThat(read.requirements())
        .extracting(Requirement::id)
        .containsExactly(
            "common-reference-system",
            "identifiers-unique-together",
            "crossings-connected",
            "classes-comparable");
    for (Requirement requirement : read.requirements()) {
      Statement statement = requirement.statement();
      assertThat(statement.definition())
          .isEqualTo(PinnedDefinitions.named(DEFINITIONS.getOrDefault(requirement.id(), "")));
      assertThat(json(statement.parameters())).isEqualTo(parameters(requirement.id()));
      boolean atCrossings = json(statement.parameters()).contains("crossings");
      assertThat(
              "{\"operator\":\"%s\",\"value\":\"%s\"}"
                  .formatted(
                      requirement.condition().operator().specName(),
                      requirement.condition().expected().value()))
          .isEqualTo(atCrossings ? profile.atCrossings : Profile.ROADS.atCrossings);
      assertThat(json(Objects.requireNonNull(requirement.evidence()).toJson()))
          .isEqualTo("{\"allowedCoverage\":[\"complete\"],\"maxAssessmentAgeSeconds\":31536000}");
    }
  }

  /** AC-2: one report serves both, and the evaluator can tell them apart by their purpose. */
  @Test
  void bothNeedTheSameMeasurements() throws IOException {
    FitnessProfile roads = Profile.ROADS.read();
    FitnessProfile map = Profile.MAP.read();
    assertThat(map.requirements())
        .extracting(Requirement::statement)
        .isEqualTo(roads.requirements().stream().map(Requirement::statement).toList());
    assertThat(map.purpose().id()).isNotEqualTo(roads.purpose().id());
  }

  @ParameterizedTest
  @EnumSource
  void everyRequirementSaysWhatWhyAndWhereFrom(Profile profile) throws IOException {
    for (Requirement requirement : profile.read().requirements()) {
      String text = String.valueOf(requirement.description());
      assertThat(text.split("(?<=\\.) ")).as(requirement.id()).hasSizeBetween(1, 3);
      assertThat(text).contains(SOURCES.getOrDefault(requirement.id(), "?"));
      assertThat(text.substring(text.lastIndexOf(';')))
          .contains("limit", "of this project")
          .contains(
              switch (requirement.id()) {
                case "crossings-connected" -> "tolerance and search radius are proposals";
                case "classes-comparable" -> "search radius are proposals";
                default -> "is a proposal";
              });
    }
  }

  @ParameterizedTest
  @EnumSource
  void thePurposeSaysWhatTheProfileIsNot(Profile profile) throws IOException {
    String text = String.valueOf(profile.read().purpose().description());
    List<String> sentences = List.of(text.split("(?<=\\.) "));
    assertThat(sentences.get(0)).contains("proposal", "not adopted yet");
    assertThat(sentences.get(1)).contains("FIT is no statement of legal compliance");
    assertThat(text)
        .contains("Auria and Borea are invented countries", "Council document 17183/26");
  }

  @ParameterizedTest
  @EnumSource
  void theIndexFindsTheProfile(Profile profile) throws IOException {
    LocalDirectoryResolver index = LocalDirectoryResolver.open(RoadExamples.ARTIFACTS).value();
    assertThat(
            index.lookup(
                new ArtifactRef(profile.id, Digests.sha256(Files.readAllBytes(profile.file)))))
        .isInstanceOf(ArtifactResolver.Found.class);
  }
}
