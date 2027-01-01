package org.openfitnessframework.off.checks.interoperability.plugin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * The packaged plug-in JAR of this repository (PROJ-3 AC-1 to AC-13): content, JAR manifest,
 * published POM, manifest consistency, definition pins and loading through the engine. Runs after
 * {@code package} against {@code target/off-checks-interoperability-<version>.jar}, with and
 * without checks in it (AC-5).
 */
class PluginJarIT {

  private static Path jarFile() {
    String configured = System.getProperty("plugin.jar");
    assertThat(configured).as("system property plugin.jar (set by the POM)").isNotBlank();
    return Path.of(configured);
  }

  private static PluginJar jar() {
    return PluginJar.read(jarFile());
  }

  @Test
  void theMainArtifactIsThePluginJarWithLicenseAndNotice() {
    assertThat(jarFile().getFileName())
        .hasToString("off-checks-interoperability-" + SamplePlugin.pluginVersion() + ".jar");
    assertThat(jar().names())
        .contains(
            "META-INF/LICENSE",
            "META-INF/NOTICE",
            "org/openfitnessframework/off/checks/interoperability/InteroperabilityChecksInfo.class");
  }

  @Test
  void theJarHasOnlyAllowedEntriesAndItsManifestEntries() {
    assertThat(JarContentRules.mainJar().check(jar())).isEmpty();
  }

  @Test
  void thePublishedPomNeedsNothingAtRuntime() throws Exception {
    List<String> dependencies = dependencies(Path.of("pom.xml"));

    assertThat(dependencies)
        .contains(
            "org.open-fitness-framework:off-core:provided",
            "org.open-fitness-framework:off-engine-spi:provided",
            "org.jspecify:jspecify:provided",
            "org.xerial:sqlite-jdbc:provided")
        .allSatisfy(d -> assertThat(d).matches(".*:(provided|test)"));
  }

  @Test
  void theJarIsConsistentAndItsDefinitionsArePinned() {
    assertThat(ManifestConsistency.check(jar(), SamplePlugin.pluginVersion())).isEmpty();
    assertThat(DefinitionPins.check(jar(), PinnedDefinitions.MAIN)).isEmpty();
  }

  @Test
  void theEngineLoadsExactlyTheDeclaredChecks() {
    Set<String> declared = ManifestConsistency.declaredChecks(jar());
    if (declared.isEmpty()) {
      // no check yet, so this is no plug-in for the engine; the next one takes the other way
      assertThat(jar().names())
          .doesNotContain(
              "META-INF/ofe/plugin-manifest.json",
              "META-INF/services/org.openfitnessframework.off.engine.spi.Check");
      return;
    }
    try (EngineHarness harness = EngineHarness.forPackagedJar()) {
      assertThat(harness.registry().checks())
          .extracting(c -> c.id())
          .containsExactlyInAnyOrderElementsOf(declared);
    }
  }

  @Test
  void theMainClassesAreNotOnTheIntegrationTestClassPath() {
    // otherwise the engine would load the plug-in's checks from the class path, not from the JAR
    assertThatThrownBy(() ->
            Class.forName(
                "org.openfitnessframework.off.checks.interoperability.InteroperabilityChecksInfo"))
        .isInstanceOf(ClassNotFoundException.class);
  }

  /** groupId, artifactId and scope (default compile) of the POM's direct dependencies. */
  private static List<String> dependencies(Path pom) throws Exception {
    DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
    factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
    factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
    factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
    factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
    factory.setNamespaceAware(true);
    Element project = factory.newDocumentBuilder().parse(pom.toFile()).getDocumentElement();
    List<String> result = new ArrayList<>();
    Element dependencies = child(project, "dependencies");
    if (dependencies == null) {
      return result;
    }
    NodeList nodes = dependencies.getChildNodes();
    for (int i = 0; i < nodes.getLength(); i++) {
      if (nodes.item(i) instanceof Element d && d.getLocalName().equals("dependency")) {
        result.add(
            text(d, "groupId", "")
                + ":"
                + text(d, "artifactId", "")
                + ":"
                + text(d, "scope", "compile"));
      }
    }
    return result;
  }

  private static @org.jspecify.annotations.Nullable Element child(Element parent, String name) {
    for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) {
      if (n instanceof Element e && name.equals(e.getLocalName())) {
        return e;
      }
    }
    return null;
  }

  private static String text(Element parent, String name, String fallback) {
    Element e = child(parent, name);
    return e == null ? fallback : e.getTextContent().strip();
  }
}
