package org.openfitnessframework.off.checks.interoperability.plugin;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.openfitnessframework.off.checks.interoperability.plugin.BrokenSamples.Variant;
import org.openfitnessframework.off.checks.interoperability.plugin.ManifestConsistency.Finding;
import org.openfitnessframework.off.checks.interoperability.plugin.ManifestConsistency.Rule;
import org.openfitnessframework.off.core.canon.Digests;
import org.openfitnessframework.off.core.model.ArtifactRef;

/**
 * The manifest consistency test on the sample plug-in and its broken variants (PROJ-3 AC-6 to
 * AC-12, EC-1 to EC-3).
 */
class ManifestConsistencyTest {

  @TempDir Path dir;

  private List<Finding> check(SamplePlugin sample) {
    return ManifestConsistency.check(
        PluginJar.read(sample.build(dir)), SamplePlugin.pluginVersion());
  }

  @Test
  void theGoodSampleIsConsistent() {
    assertThat(check(SamplePlugin.standard())).isEmpty();
  }

  @Test
  void aJarWithoutServiceFileAndManifestHasNothingToCheck() {
    assertThat(check(SamplePlugin.standard().serviceFile(null).withoutManifest())).isEmpty();
  }

  static List<Variant> variants() {
    return BrokenSamples.all();
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("variants")
  void aBrokenSampleBreaksExactlyItsRule(Variant variant) {
    List<Finding> findings = check(variant.model());

    assertThat(findings.stream().map(Finding::rule).collect(Collectors.toSet()))
        .as("rules broken by %s: %s", variant.name(), findings)
        .containsExactly(variant.rule());
    for (Finding finding : findings) {
      assertThat(finding.toString())
          .startsWith(variant.name() + ".jar: ")
          .contains(variant.rule().name());
    }
    assertThat(findings)
        .as("a finding names check %s and definition %s", variant.check(), variant.definition())
        .anySatisfy(f -> {
          assertThat(f.check()).isEqualTo(variant.check());
          assertThat(f.definition()).isEqualTo(variant.definition());
          if (variant.check() != null) {
            assertThat(f.toString()).contains("check " + variant.check());
          }
          if (variant.definition() != null) {
            assertThat(f.toString()).contains("definition " + variant.definition());
          }
        });
  }

  @Test
  void theDigestCoversTheExactBytesOfADocument() {
    String text = new String(SamplePlugin.definitionBytes("contains-word"), UTF_8);
    byte[] crlf = text.replace("\n", "\r\n").getBytes(UTF_8);
    SamplePlugin sample = SamplePlugin.standard().replaceDocument("contains-word", crlf);

    assertThat(ManifestConsistency.declaredDefinitions(PluginJar.read(sample.build(dir))))
        .contains(new ArtifactRef(BrokenSamples.CONTAINS_WORD, Digests.sha256(crlf)))
        .doesNotContain(SamplePlugin.definition("contains-word"));
    assertThat(check(sample)).isEmpty();
    assertThat(
            check(
                SamplePlugin.standard()
                    .resource("definitions/sample-contains-word-1.0.json", crlf)))
        .extracting(Finding::rule)
        .containsExactly(Rule.DEFINITION_DIGEST);
    byte[] withMark = ("\uFEFF" + text).getBytes(UTF_8);
    assertThat(check(SamplePlugin.standard().replaceDocument("contains-word", withMark)))
        .extracting(Finding::rule)
        .doesNotContain(Rule.DEFINITION_DIGEST);
  }

  @Test
  void everyRuleHasABrokenSample() {
    Set<Rule> covered =
        BrokenSamples.all().stream()
            .map(Variant::rule)
            .filter(Objects::nonNull)
            .collect(Collectors.toCollection(() -> EnumSet.noneOf(Rule.class)));
    assertThat(covered).isEqualTo(EnumSet.allOf(Rule.class));
  }

  @Test
  void theDeclaredDefinitionsAreTheManifestsArtifactRefs() {
    PluginJar jar = PluginJar.read(SamplePlugin.standard().build(dir));
    assertThat(ManifestConsistency.declaredDefinitions(jar))
        .containsExactlyInAnyOrder(
            SamplePlugin.definition("contains-listed-words"),
            SamplePlugin.definition("contains-word"),
            SamplePlugin.definition("numbers-only"),
            SamplePlugin.definition("row-count"),
            SamplePlugin.definition("no-output"),
            SamplePlugin.definition("returns-null"),
            SamplePlugin.definition("slow"),
            SamplePlugin.definition("throws"),
            SamplePlugin.definition("all-located"),
            SamplePlugin.definition("object-types"),
            SamplePlugin.definition("objects"));
    assertThat(ManifestConsistency.declaredChecks(jar))
        .containsExactly(
            SamplePlugin.SAMPLE_CHECK,
            SamplePlugin.GEOPACKAGE_CHECK,
            SamplePlugin.MISBEHAVING_CHECK,
            SamplePlugin.OBJECT_TYPES_CHECK);
  }
}
