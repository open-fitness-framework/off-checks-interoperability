package org.openfitnessframework.off.checks.interoperability.e2e;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.openfitnessframework.off.checks.interoperability.plugin.SamplePlugin;
import org.openfitnessframework.off.core.canon.Jcs;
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
    this(work, SamplePlugin.standard().build(Files.createDirectories(work.resolve("sample"))));
  }

  /**
   * Installs a plug-in and generates the key.
   *
   * @param work an empty working folder
   * @param plugin the JAR
   * @throws IOException if a folder cannot be created
   */
  CommandLine(Path work, Path plugin) throws IOException {
    this.work = work.toAbsolutePath();
    ofe = new Ofe(this.work);
    plugins = Files.createDirectories(this.work.resolve("plugins"));
    Files.copy(plugin, plugins.resolve(plugin.getFileName()));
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
    return assess(data, evidence, sampleDefinitions());
  }

  private static List<ArtifactRef> sampleDefinitions() {
    return Reports.DEFINITIONS.stream().map(SamplePlugin::definition).toList();
  }

  /**
   * Assesses a file or a folder.
   *
   * @param data the file or folder
   * @param evidence the folder the evidence is stored in, or {@code null} for none
   * @param definitions what is assessed, without parameters
   * @return the finished run
   * @throws IOException if the order cannot be written or the report cannot be read
   */
  Assessed assess(Path data, @Nullable Path evidence, List<ArtifactRef> definitions)
      throws IOException {
    int n = ++run;
    Path order = work.resolve("order-" + n + ".json");
    Path report = work.resolve("report-" + n + ".jws");
    Files.writeString(order, order("path", data.toAbsolutePath().toString(), definitions), UTF_8);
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
    return order(kind, location, sampleDefinitions());
  }

  private static String order(String kind, String location, List<ArtifactRef> definitions) {
    String statements =
        definitions.stream()
            .map(d ->
                "{\"id\":\"s"
                    + definitions.indexOf(d)
                    + "\",\"definition\":"
                    + new String(Jcs.write(d.toJson()).value(), UTF_8)
                    + ",\"parameters\":{}}")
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
