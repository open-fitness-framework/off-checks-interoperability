package org.openfitnessframework.off.checks.interoperability.e2e;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;
import org.openfitnessframework.off.checks.interoperability.plugin.SamplePlugin;
import org.openfitnessframework.off.core.canon.Jcs;
import org.openfitnessframework.off.core.json.OffJson;
import org.openfitnessframework.off.core.model.ArtifactRef;

/**
 * {@code ofe assess} of the released engine with the sample plug-in: a working folder with the
 * plug-in directory and a signing key generated at test time.
 */
final class CommandLine {

  /** The issuer of the reports, also of {@code runner/compose.yml}. */
  static final String ISSUER = "https://ofe.test.example/issuer";

  private static final String ASSET = "https://data.example.org/things";

  private final Path work;
  private final Ofe ofe;
  private final Path plugins;
  private final Path key;
  private final Reports reports;
  private int run;

  /**
   * Builds the sample plug-in and generates the key.
   *
   * @param work an empty working folder
   * @throws IOException if a folder cannot be created
   */
  CommandLine(Path work) throws IOException {
    this(work, folder -> SamplePlugin.standard().build(folder));
  }

  /**
   * Installs a plug-in and generates the key.
   *
   * @param work an empty working folder
   * @param plugin the JAR
   * @throws IOException if a folder cannot be created
   */
  CommandLine(Path work, Path plugin) throws IOException {
    this(work, folder -> Files.copy(plugin, folder.resolve(plugin.getFileName())));
  }

  /** Puts a plug-in JAR into the plug-in directory. */
  interface Install {
    void into(Path folder) throws IOException;
  }

  /**
   * Installs any plug-in and generates the key.
   *
   * @param work an empty working folder
   * @param plugin installs the plug-in
   * @throws IOException if a folder cannot be created
   */
  CommandLine(Path work, Install plugin) throws IOException {
    this.work = work.toAbsolutePath();
    ofe = new Ofe(this.work);
    plugins = Files.createDirectories(this.work.resolve("plugins"));
    plugin.into(plugins);
    key = Files.createDirectories(this.work.resolve("keys")).resolve("signing-key.jwk");
    ofe.run("keys", "generate", "--issuer", ISSUER, "--out", key.toString()).ok();
    Path jwks = this.work.resolve("jwks.json");
    ofe.run(
            "keys",
            "export-jwks",
            "--issuer",
            ISSUER,
            "--signing-key",
            key.toString(),
            "--out",
            jwks.toString())
        .ok();
    reports = Reports.fromJwks(Files.readAllBytes(jwks));
  }

  /**
   * The verifier of this issuer's reports.
   *
   * @return the verifier
   */
  Reports reports() {
    return reports;
  }

  /**
   * The method of the engine, as its reports name it.
   *
   * @return the reference
   */
  ArtifactRef method() {
    String reference = ofe.run("method", "--ref").ok().stdout();
    return ArtifactRef.read(OffJson.parse(reference.getBytes(UTF_8)).value()).value();
  }

  /**
   * The plug-in directory with the sample JAR.
   *
   * @return the folder
   */
  Path plugins() {
    return plugins;
  }

  /**
   * Assesses a file.
   *
   * @param data the file
   * @param evidence the folder the evidence is stored in, or {@code null} for none
   * @return the finished run
   * @throws IOException if the order cannot be written or the report cannot be read
   */
  Assessed assess(Path data, @Nullable Path evidence) throws IOException {
    return assess(data, evidence, Reports.sampleDefinitions());
  }

  /**
   * Assesses a file or folder.
   *
   * @param data the file or folder
   * @param evidence the folder the evidence is stored in, or {@code null} for none
   * @param definitions one definition for each statement
   * @return the finished run
   * @throws IOException if the order cannot be written or the report cannot be read
   */
  Assessed assess(Path data, @Nullable Path evidence, List<ArtifactRef> definitions)
      throws IOException {
    return assess(data, evidence, definitions, "{}", null);
  }

  /**
   * Assesses a file or a folder with pinned files.
   *
   * @param data the file or folder
   * @param evidence the folder the evidence is stored in, or {@code null} for none
   * @param definitions what is assessed
   * @param parameters the parameters of every definition as JSON
   * @param artifacts a folder with pinned files and {@code artifacts.json}, or {@code null}
   * @return the finished run
   * @throws IOException if the order cannot be written or the report cannot be read
   */
  Assessed assess(
      Path data,
      @Nullable Path evidence,
      List<ArtifactRef> definitions,
      String parameters,
      @Nullable Path artifacts)
      throws IOException {
    return assess(
        order("path", data.toAbsolutePath().toString(), definitions, parameters),
        evidence,
        artifacts);
  }

  /**
   * Carries out an order.
   *
   * @param content the order as JSON
   * @param evidence the folder the evidence is stored in, or {@code null} for none
   * @param artifacts a folder with pinned files and {@code artifacts.json}, or {@code null}
   * @return the finished run
   * @throws IOException if the order cannot be written or the report cannot be read
   */
  Assessed assess(String content, @Nullable Path evidence, @Nullable Path artifacts)
      throws IOException {
    int n = ++run;
    Path order = work.resolve("order-" + n + ".json");
    Path report = work.resolve("report-" + n + ".jws");
    Files.writeString(order, content, UTF_8);
    List<String> args =
        new ArrayList<>(
            List.of(
                "assess",
                "--order",
                order.toString(),
                "--issuer",
                ISSUER,
                "--signing-key",
                key.toString(),
                "--plugin-dir",
                plugins.toString(),
                "--out",
                report.toString()));
    if (artifacts != null) {
      args.addAll(List.of("--artifact-dir", artifacts.toString()));
    }
    if (evidence != null) {
      args.addAll(
          List.of(
              "--evidence-base-url",
              "https://ofe.test.example/evidence/",
              "--evidence-dir",
              evidence.toString()));
    }
    Ofe.Exit exit = ofe.run(args.toArray(String[]::new)).ok();
    return new Assessed(exit, Files.readString(report, UTF_8));
  }

  /**
   * The order for one file and both definitions of the GeoPackage check.
   *
   * @param kind {@code path} or {@code url}
   * @param location where the file is
   * @return the order as JSON
   */
  static String order(String kind, String location) {
    return order(kind, location, Reports.sampleDefinitions(), "{}");
  }

  /**
   * The order for a profile.
   *
   * @param profile the profile
   * @param location where the data is, as the JSON object of the order format
   * @return the order as JSON
   */
  static String order(ArtifactRef profile, String location) {
    return "{\"format\":\"https://open-fitness-framework.org/ofe/order/v1\",\"snapshot\":{"
        + "\"assetId\":\"https://data.example.org/roads\","
        + "\"representationId\":\"https://data.example.org/roads/file\","
        + "\"snapshotId\":\"https://data.example.org/roads/file/1\",\"location\":"
        + location
        + "},\"profile\":"
        + new String(Jcs.write(profile.toJson()).value(), UTF_8)
        + "}";
  }

  private static String order(
      String kind, String location, List<ArtifactRef> definitions, String parameters) {
    String statements =
        IntStream.range(0, definitions.size())
            .mapToObj(i ->
                "{\"id\":\"s"
                    + i
                    + "\",\"definition\":"
                    + new String(Jcs.write(definitions.get(i).toJson()).value(), UTF_8)
                    + ",\"parameters\":"
                    + parameters
                    + "}")
            .collect(Collectors.joining(","));
    return "{\"format\":\"https://open-fitness-framework.org/ofe/order/v1\",\"snapshot\":"
        + jsonObject(
            Map.of(
                "assetId", ASSET,
                "representationId", ASSET + "/gpkg",
                "snapshotId", ASSET + "/gpkg/1"),
            ",\"location\":" + jsonObject(Map.of(kind, location), ""))
        + ",\"statements\":["
        + statements
        + "]}";
  }

  private static String jsonObject(Map<String, String> members, String last) {
    return members.entrySet().stream()
        .map(e ->
            "\""
                + e.getKey()
                + "\":\""
                + e.getValue().replace("\\", "\\\\").replace("\"", "\\\"")
                + "\"")
        .collect(Collectors.joining(",", "{", last + "}"));
  }

  /**
   * A finished run.
   *
   * @param exit the process, which exited 0
   * @param jws the report
   */
  record Assessed(Ofe.Exit exit, String jws) {}
}
