package org.openfitnessframework.off.checks.interoperability.e2e;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.openfitnessframework.off.checks.interoperability.example.RoadExamples;
import org.openfitnessframework.off.checks.interoperability.plugin.PinnedDefinitions;
import org.openfitnessframework.off.checks.interoperability.plugin.PluginJar;
import org.openfitnessframework.off.core.definition.DefinitionEntry;
import org.openfitnessframework.off.core.jose.VerifiedReport;
import org.openfitnessframework.off.core.model.ArtifactRef;
import org.openfitnessframework.off.core.model.FitnessDecision;

/**
 * Data of the example countries on its way from data to decision: a dataset of one country
 * (PROJ-9), or both side by side (PROJ-14).
 *
 * @param folder the folder with data, description and models, or with such a folder for each
 *     country
 */
record CountryData(Path folder) {

  /**
   * A published dataset.
   *
   * @param name for example {@code auria/1}
   * @return the dataset
   */
  static CountryData published(String name) {
    return new CountryData(RoadExamples.ROADS.resolve(name));
  }

  /**
   * The folder with the pinned files that the engine gets: that of the repository, or the unpacked
   * archive of a release (PROJ-10 AC-9).
   */
  static final Path PINNED = Path.of(Ofe.property("artifact.dir")).toAbsolutePath();

  /**
   * The definitions of the plug-in with their documents.
   *
   * @param jar the packaged plug-in
   * @return one entry for each
   */
  static List<DefinitionEntry> definitions(Path jar) {
    List<DefinitionEntry> entries = new ArrayList<>();
    for (ArtifactRef definition : PinnedDefinitions.MAIN) {
      String name = definition.id().replaceAll(".*/defs/(.*)/(.*)", "definitions/$1-$2.json");
      entries.add(
          DefinitionEntry.genericOnly(
              definition, Objects.requireNonNull(PluginJar.read(jar).bytes(name))));
    }
    return entries;
  }

  /** The paths of the files below the folder. */
  List<String> files() {
    try (Stream<Path> files = Files.walk(folder)) {
      return files
          .filter(Files::isRegularFile)
          .map(f -> folder.relativize(f).toString().replace('\\', '/'))
          .sorted()
          .toList();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /**
   * The data as a list of files for an order.
   *
   * @param url the address of a file by its path
   * @return the location as JSON
   */
  String remoteLocation(UnaryOperator<String> url) {
    return files().stream()
        .map(path -> "{\"path\":\"" + path + "\",\"url\":\"" + url.apply(path) + "\"}")
        .collect(Collectors.joining(",", "{\"files\":[", "]}"));
  }

  /**
   * Assesses the data with a profile on the command line.
   *
   * @param profile the profile
   * @param ofe the command line with the packaged plug-in
   * @param evidence the folder for the evidence, or {@code null}
   * @return the finished run
   */
  CommandLine.Assessed assess(PublishedProfile profile, CommandLine ofe, @Nullable Path evidence)
      throws IOException {
    String path = folder.toAbsolutePath().toString().replace("\\", "\\\\");
    return ofe.assess(
        CommandLine.order(profile.reference(), "{\"path\":\"" + path + "\"}"), evidence, PINNED);
  }

  /**
   * Verifies a report and evaluates it with a profile.
   *
   * @param profile the profile
   * @param ofe the command line that issued it
   * @param jws the report
   * @param method the method of the engine
   * @param definitions the definitions with their documents
   * @return the verified report and the decision
   */
  static Decided decide(
      PublishedProfile profile,
      CommandLine ofe,
      String jws,
      ArtifactRef method,
      List<DefinitionEntry> definitions) {
    VerifiedReport report = ofe.reports().verify(jws, definitions);
    return new Decided(
        report, ofe.reports().evaluate(jws, report, profile.bytes(), definitions, method));
  }

  /**
   * The end of the way.
   *
   * @param report the verified report
   * @param decision the decision
   */
  record Decided(VerifiedReport report, FitnessDecision decision) {}
}
