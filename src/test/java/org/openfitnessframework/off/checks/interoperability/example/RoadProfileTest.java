package org.openfitnessframework.off.checks.interoperability.example;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.openfitnessframework.off.checks.interoperability.plugin.PinnedDefinitions;
import org.openfitnessframework.off.core.Validation;
import org.openfitnessframework.off.core.canon.Digests;
import org.openfitnessframework.off.core.canon.Jcs;
import org.openfitnessframework.off.core.model.ArtifactRef;
import org.openfitnessframework.off.core.model.CoverageKind;
import org.openfitnessframework.off.core.model.FitnessProfile;
import org.openfitnessframework.off.core.model.Requirement;
import org.openfitnessframework.off.core.resolve.ArtifactResolver;
import org.openfitnessframework.off.core.resolve.LocalDirectoryResolver;

/** The profile <i>INSPIRE Seamless Use – Roads</i> (PROJ-9 AC-10 to AC-12). */
class RoadProfileTest {

  private static final Map<String, String> DEFINITIONS = new LinkedHashMap<>();
  private static final Map<String, String> SOURCES =
      Map.of(
          "identifiers-complete", "Article 7(1)(b)",
          "identifiers-unique", "Article 7(1)(b)",
          "spatial-reference", "Article 7(1)(a)",
          "key-elements-documented", "Article 7(1)(c)",
          "codes-documented", "Article 7(1)(c)",
          "mandatory-elements", "proposed by this project, for combined use");

  static {
    DEFINITIONS.put("identifiers-complete", "identifier-completeness");
    DEFINITIONS.put("identifiers-unique", "identifier-uniqueness");
    DEFINITIONS.put("spatial-reference", "spatial-reference-consistency");
    DEFINITIONS.put("key-elements-documented", "key-element-documentation");
    DEFINITIONS.put("codes-documented", "code-documentation");
    DEFINITIONS.put("mandatory-elements", "mandatory-element-completeness");
  }

  private static FitnessProfile profile() throws IOException {
    Validation<FitnessProfile> read = FitnessProfile.read(Files.readAllBytes(RoadExamples.PROFILE));
    assertThat(read.violations()).isEmpty();
    return read.value();
  }

  private static ArtifactRef model(String name) throws IOException {
    return new ArtifactRef(
        "https://open-fitness-framework.org/models/road-core/0.1/" + name,
        Digests.sha256(
            Files.readAllBytes(RoadExamples.ARTIFACTS.resolve("models/road-core/0.1/" + name))));
  }

  @Test
  void theProfileHasExactlyTheSixRequirements() throws IOException {
    FitnessProfile profile = profile();
    assertThat(profile.id()).isEqualTo(RoadExamples.PROFILE_ID);
    assertThat(profile.version()).isEqualTo("0.1");
    assertThat(profile.name())
        .isEqualTo("INSPIRE Seamless Use – Roads – Minimum Interoperability Profile (proposal)");
    assertThat(profile.requirements())
        .extracting(Requirement::id)
        .containsExactlyElementsOf(DEFINITIONS.keySet());
    for (Requirement requirement : profile.requirements()) {
      assertThat(requirement.statement().definition())
          .isEqualTo(PinnedDefinitions.named(DEFINITIONS.getOrDefault(requirement.id(), "")));
      assertThat(new String(Jcs.write(requirement.condition().toJson()).value(), UTF_8))
          .isEqualTo(
              "{\"expected\":{\"type\":\"decimal\",\"unit\":\"http://qudt.org/vocab/unit/UNITLESS\","
                  + "\"value\":\"1\"},\"operator\":\"eq\"}");
      assertThat(new String(Jcs.write(requirement.statement().parameters()).value(), UTF_8))
          .isEqualTo(
              requirement.id().equals("mandatory-elements")
                  ? "{\"models\":["
                      + new String(Jcs.write(model("road-link.json").toJson()).value(), UTF_8)
                      + ","
                      + new String(Jcs.write(model("road-node.json").toJson()).value(), UTF_8)
                      + "]}"
                  : "{}");
    }
  }

  @Test
  void everyRequirementSaysWhatWhyAndWhereFrom() throws IOException {
    for (Requirement requirement : profile().requirements()) {
      String text = String.valueOf(requirement.description());
      assertThat(text.split("(?<=\\.) ")).as(requirement.id()).hasSizeBetween(1, 3);
      assertThat(text).contains("Source: ", SOURCES.getOrDefault(requirement.id(), "?"));
      assertThat(
              new String(
                  Jcs.write(Objects.requireNonNull(requirement.evidence()).toJson()).value(),
                  UTF_8))
          .isEqualTo(
              "{\"allowedCoverage\":[\""
                  + CoverageKind.COMPLETE.name().toLowerCase(java.util.Locale.ROOT)
                  + "\"],\"maxAssessmentAgeSeconds\":31536000}");
    }
  }

  @Test
  void theProfileSaysThatItIsAProposal() throws IOException {
    String text = String.valueOf(profile().purpose().description());
    List<String> sentences = List.of(text.split("(?<=\\.) "));
    assertThat(sentences.get(0)).contains("proposal", "not adopted yet");
    assertThat(sentences.get(1)).contains("FIT is no statement of legal compliance");
    assertThat(text).contains("Council document 17183/26");
  }

  @Test
  void theIndexFindsEveryPinnedFile() throws IOException {
    LocalDirectoryResolver index = LocalDirectoryResolver.open(RoadExamples.ARTIFACTS).value();
    ArtifactRef profile =
        new ArtifactRef(
            RoadExamples.PROFILE_ID, Digests.sha256(Files.readAllBytes(RoadExamples.PROFILE)));
    for (ArtifactRef reference :
        List.of(model("road-link.json"), model("road-node.json"), profile)) {
      assertThat(index.lookup(reference))
          .as(reference.id())
          .isInstanceOf(ArtifactResolver.Found.class);
    }
  }
}
