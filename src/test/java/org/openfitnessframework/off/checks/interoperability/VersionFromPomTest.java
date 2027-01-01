package org.openfitnessframework.off.checks.interoperability;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** The version of the plug-in stands only in {@code pom.xml} (PROJ-3 AC-10). */
class VersionFromPomTest {

  private static final Path MANIFEST =
      Path.of("src", "main", "resources", "META-INF", "ofe", "plugin-manifest.json");

  /** The members of a check entry, not the {@code v1} of the format. */
  private static final Pattern VERSION = Pattern.compile("\"version\"\\s*:\\s*\"([^\"]*)\"");

  @Test
  void theChecksTakeTheVersionOfTheProject() {
    assertThat(InteroperabilityChecksInfo.VERSION)
        .isNotBlank()
        .isEqualTo(System.getProperty("plugin.version"));
  }

  @Test
  void theManifestInTheSourcesNamesNoVersionOfItsOwn() throws IOException {
    // without a check there is no manifest yet
    String manifest = Files.exists(MANIFEST) ? Files.readString(MANIFEST, UTF_8) : "";

    assertThat(versions(manifest)).allMatch("${project.version}"::equals);
    assertThat(versions("{\"version\": \"1.2\"}")).containsExactly("1.2");
  }

  private static List<String> versions(String manifest) {
    return VERSION.matcher(manifest).results().map(m -> m.group(1)).toList();
  }
}
