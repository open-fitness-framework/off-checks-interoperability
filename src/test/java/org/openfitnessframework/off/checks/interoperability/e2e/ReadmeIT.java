package org.openfitnessframework.off.checks.interoperability.e2e;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.openfitnessframework.off.checks.interoperability.example.RoadExamples;
import org.openfitnessframework.off.core.canon.Digests;
import org.openfitnessframework.off.core.json.JsonArray;
import org.openfitnessframework.off.core.json.JsonValue;
import org.openfitnessframework.off.core.json.OffJson;
import org.openfitnessframework.off.core.model.FitnessProfile;

/**
 * Runs the commands of {@code README.md} as written, one after the other, in a folder that looks
 * like a copy of this repository after the build, with the released engine as {@code ofe.jar}
 * (PROJ-9 AC-20), and then those of the guide {@code docs/cross-border.md} (PROJ-14 AC-15). Left
 * out are {@code ./mvnw}, which is the build that runs this test, and the section for operators,
 * which installs a published release.
 */
@DisabledOnOs(OS.WINDOWS)
class ReadmeIT {

  private static final Pattern COMMANDS = Pattern.compile("```sh\n(.*?)```", Pattern.DOTALL);

  /** Needs a published release and tools of an operator, so it cannot run here (PROJ-10 AC-15). */
  private static final Pattern INSTALL =
      Pattern.compile("^## Install$.*?(?=^## )", Pattern.MULTILINE | Pattern.DOTALL);

  private static final List<String> BUILDS = List.of("./mvnw -B package", "./mvnw -B verify");

  private static String run(Path folder, String script) throws IOException, InterruptedException {
    Path output = Files.createTempFile(folder, "output", ".txt");
    ProcessBuilder builder =
        new ProcessBuilder("sh", "-eu", "-c", script)
            .directory(folder.toFile())
            .redirectErrorStream(true)
            .redirectOutput(output.toFile());
    String javaBin = Path.of(System.getProperty("java.home"), "bin").toString();
    builder
        .environment()
        .merge("PATH", javaBin, (path, first) -> first + File.pathSeparator + path);
    Process process = builder.start();
    if (!process.waitFor(180, TimeUnit.SECONDS)) {
      process.destroyForcibly();
      throw new AssertionError("timed out: " + script);
    }
    String text = Files.readString(output, UTF_8);
    assertThat(process.exitValue()).as("%s%n%s", script, text).isZero();
    return text;
  }

  private static void copy(Path from, Path to) throws IOException {
    try (Stream<Path> files = Files.walk(from)) {
      for (Path file : files.filter(Files::isRegularFile).toList()) {
        Path target = to.resolve(from.relativize(file).toString());
        Files.createDirectories(target.getParent());
        Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING);
      }
    }
  }

  /** A folder like a copy of this repository after the build, with the engine. */
  private static void prepare(Path folder) throws IOException {
    copy(RoadExamples.ROADS, folder.resolve("artifacts/examples/roads"));
    copy(CountryData.PINNED, folder.resolve("artifacts"));
    Files.copy(Path.of(Ofe.property("ofe.jar")), folder.resolve("ofe.jar"));
    Path jar = Path.of(Ofe.property("plugin.jar"));
    Files.copy(jar, Files.createDirectories(folder.resolve("target")).resolve(jar.getFileName()));
  }

  /** The commands of the README, without the build and the section for operators. */
  private static List<String> readme() throws IOException {
    String readme = Files.readString(Path.of("README.md"), UTF_8);
    assertThat(readme).containsPattern(INSTALL);
    List<String> scripts = new ArrayList<>();
    for (String script : commands(INSTALL.matcher(readme).replaceFirst(""))) {
      String rest = script;
      for (String build : BUILDS) {
        rest = rest.replace(build + "\n", "");
      }
      assertThat(rest).doesNotContain("mvnw");
      scripts.add(rest);
    }
    return scripts;
  }

  private static List<String> commands(String document) {
    return COMMANDS.matcher(document).results().map(block -> block.group(1)).toList();
  }

  @Test
  void everyCommandOfTheReadmeWorksWithBorea(@TempDir Path folder) throws Exception {
    prepare(folder);
    StringBuilder output = new StringBuilder();
    for (String script : readme()) {
      output.append(run(folder, script));
    }

    // what the README says about the result
    assertThat(output)
        .containsOnlyOnce("\"codeInUse\": \"99\"")
        .contains("\"property\": \"STR_KL\"")
        .containsPattern("\"value\": 24\\b");
    assertThat(values(folder.resolve("my-check/report.json")))
        .containsExactlyInAnyOrder("1", "1", "1", "1", "0.8", "1");
  }

  @Test
  void everyCommandOfTheGuideForTwoCountriesWorks(@TempDir Path folder) throws Exception {
    prepare(folder);
    for (String script : readme()) {
      // steps 2 and 3 of the README, plug-in and key; step 1 is the engine
      if (script.contains("my-check/plugins/") || script.contains("keys generate")) {
        run(folder, script);
      }
    }
    String guide = Files.readString(Path.of("docs/cross-border.md"), UTF_8);
    StringBuilder output = new StringBuilder();
    for (String script : commands(guide)) {
      output.append(run(folder, script));
    }

    // what the guide says about the result
    assertThat(output)
        .containsOnlyOnce("\"TOO_FAR_APART\"")
        .containsOnlyOnce("\"CLASS_NOT_EXPLAINED\"")
        .containsOnlyOnce("\"codeInUse\": \"99\"")
        .contains(
            """
            "value":"1"
            "value":"1"
            "value":"0.9"
            "value":"0.9"
            """)
        .contains(
            Digests.sha256(Files.readAllBytes(folder.resolve("my-border/artifacts/crossings.json")))
                .value());
    assertThat(values(folder.resolve("my-border/report.json")))
        .containsExactly("1", "1", "0.9", "0.9");
    assertThat(values(folder.resolve("my-border/my-report.json")))
        .containsExactly("1", "1", "0.5", "1");
    FitnessProfile profile =
        FitnessProfile.read(Files.readAllBytes(folder.resolve("my-border/profile.json"))).value();
    assertThat(profile.id()).isEqualTo("https://example.org/profiles/my-border/0.1");
    assertThat(profile.name()).isEqualTo("Roads across my border");
  }

  /** The values of all records of a readable report. */
  private static List<String> values(Path file) throws IOException {
    JsonValue report = OffJson.parse(Files.readAllBytes(file)).value();
    JsonValue content = Reports.member(Reports.member(report, "credentialSubject"), "offReport");
    return ((JsonArray) Reports.member(content, "assertions"))
        .elements().stream().map(r -> Reports.text(Reports.member(r, "value"), "value")).toList();
  }
}
