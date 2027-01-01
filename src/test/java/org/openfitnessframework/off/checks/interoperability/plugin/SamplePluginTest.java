package org.openfitnessframework.off.checks.interoperability.plugin;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The sample plug-in JAR built at test time (PROJ-3 AC-2). */
class SamplePluginTest {

  @TempDir Path dir;

  @Test
  void theEvidenceOfThisPluginIsPartOfTheSampleUnderItsOwnPackage() {
    PluginJar jar = PluginJar.read(SamplePlugin.standard().build(dir));

    assertThat(jar.names())
        .contains("org/example/ofe/sample/evidence/internal/EvidenceWriter.class");
    assertThat(JarContentRules.sample().check(jar)).isEmpty();
  }

  @Test
  void theSampleJarIsReproducible() throws Exception {
    Path first = SamplePlugin.standard().build(dir.resolve("a"));
    Path second = SamplePlugin.standard().build(dir.resolve("b"));
    assertThat(Files.readAllBytes(first)).isEqualTo(Files.readAllBytes(second));
  }

  @Test
  void theSampleJarIsNamedAfterThePluginVersion() {
    assertThat(SamplePlugin.standard().build(dir).getFileName())
        .hasToString(SamplePlugin.ARTIFACT_ID + "-" + SamplePlugin.pluginVersion() + ".jar");
  }
}
