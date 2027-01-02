package org.openfitnessframework.off.checks.interoperability.e2e;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.openfitnessframework.off.checks.interoperability.example.TwoCountries;
import org.openfitnessframework.off.core.jose.VerifiedReport;

/**
 * The sample plug-in and the packaged plug-in in the released image: {@code ofe serve} hands the
 * checks to {@code ofe runner}, which runs them with the restrictions the engine documents (PROJ-3
 * AC-21 to AC-23). This test guards the use of the engine's SQLite library in the check runner.
 *
 * <p>Needs Docker: runs only with {@code -Dofe.e2e.runner=true}, which the CI job "Check runner
 * (Docker)" sets, and is skipped otherwise. Asked for without Docker it fails. Keys, token and
 * certificates are generated at test time.
 */
class CheckRunnerIT {

  private static final Path COMPOSE = Path.of("src", "test", "resources", "runner", "compose.yml");
  private static final Duration START = Duration.ofMinutes(4);

  @Test
  void theCheckRunnerGivesTheRecordsOfTheCommandLine(@TempDir Path dir) throws Exception {
    assumeDocker();
    Path file = GeoPackages.marked(dir.resolve("things.gpkg"), 1000);
    CommandLine ofe = new CommandLine(Files.createDirectories(dir.resolve("ofe")));
    VerifiedReport commandLine = ofe.reports().verify(ofe.assess(file, null).jws());

    readableForTheContainer(ofe.plugins());
    int port = Services.freePort();
    try (TestGateway gateway = new TestGateway();
        TestHttps data =
            new TestHttps(Files.createDirectories(dir.resolve("tls")), "/things.gpkg", file);
        Services services = services(dir, ofe, gateway, data, port)) {
      services.up(START);
      services.awaitReady(START);

      String jws =
          services.assess(CommandLine.order("url", data.url("/things.gpkg")), gateway.token("e2e"));
      HttpResponse<String> jwks = services.send("GET", "/.well-known/jwks.json", null, null);
      VerifiedReport runner = Reports.fromJwks(jwks.body().getBytes(UTF_8)).verify(jws);

      assertThat(Reports.comparableRecords(runner))
          .hasSize(2)
          .isEqualTo(Reports.comparableRecords(commandLine));
      SqliteProof.assertReadOnly(runner);
      SqliteProof.assertLibraryOfTheEngine(runner);
      assertThat(new String(runner.payloadBytes(), UTF_8) + services.logs())
          .contains("report.issued")
          .doesNotContain(GeoPackages.MARKER)
          .doesNotContain(GeoPackages.MARKER_NUMBER);
    }
  }

  /**
   * PROJ-9 AC-16: Auria 1 and Borea 1 with the profile, each downloaded as a list of files, give
   * the records of the command line. PROJ-14 AC-10: so do both together with the cross-border one.
   */
  @Test
  void theExampleCountriesGiveTheRecordsOfTheCommandLine(@TempDir Path dir) throws Exception {
    assumeDocker();
    Map<String, CountryData> countries =
        Map.of(
            "auria",
            CountryData.published("auria/1"),
            "borea",
            CountryData.published("borea/1"),
            "both",
            new CountryData(TwoCountries.together(dir.resolve("both"), "1")));
    Path jar = Path.of(Ofe.property("plugin.jar"));
    CommandLine ofe = new CommandLine(Files.createDirectories(dir.resolve("ofe")), jar);
    Map<String, Path> served = new HashMap<>();
    countries.forEach((name, country) ->
        country
            .files()
            .forEach(path -> served.put("/" + name + "/" + path, country.folder().resolve(path))));

    readableForTheContainer(ofe.plugins());
    int port = Services.freePort();
    try (TestGateway gateway = new TestGateway();
        TestHttps data = new TestHttps(Files.createDirectories(dir.resolve("tls")), served);
        Services services = services(dir, ofe, gateway, data, port)) {
      services.up(START);
      services.awaitReady(START);
      HttpResponse<String> jwks = services.send("GET", "/.well-known/jwks.json", null, null);
      Reports runner = Reports.fromJwks(jwks.body().getBytes(UTF_8));
      for (Map.Entry<String, CountryData> country : countries.entrySet()) {
        boolean both = country.getKey().equals("both");
        PublishedProfile profile =
            both ? PublishedProfile.CROSS_BORDER_ROADS : PublishedProfile.ROADS;
        String order =
            CommandLine.order(
                profile.reference(),
                country
                    .getValue()
                    .remoteLocation(path -> data.url("/" + country.getKey() + "/" + path)));
        VerifiedReport remote =
            runner.verify(
                services.assess(order, gateway.token("e2e")), CountryData.definitions(jar));
        VerifiedReport local =
            ofe.reports()
                .verify(
                    country.getValue().assess(profile, ofe, null).jws(),
                    CountryData.definitions(jar));
        assertThat(Reports.comparableRecords(remote))
            .as(country.getKey())
            .hasSize(both ? 4 : 6)
            .isEqualTo(Reports.comparableRecords(local));
      }
    }
  }

  private static void assumeDocker() {
    assumeTrue(
        Boolean.getBoolean("ofe.e2e.runner"),
        "needs Docker: runs in the CI job \"Check runner (Docker)\", or locally with ./mvnw verify"
            + " -Dofe.e2e.runner=true");
  }

  private static Services services(
      Path dir, CommandLine ofe, TestGateway gateway, TestHttps data, int port) {
    return new Services(
        dir,
        COMPOSE,
        Map.of(
            "OFE_IMAGE",
            "ghcr.io/open-fitness-framework/off-engine:" + Ofe.property("ofe.version"),
            "OFE_PORT",
            Integer.toString(port),
            "OFE_GATEWAY_JWKS_URL",
            gateway.jwksUrl(),
            "OFE_E2E_CA_FILE",
            data.caPem().toString(),
            "OFE_E2E_PLUGIN_DIR",
            ofe.plugins().toString(),
            "OFE_E2E_ARTIFACT_DIR",
            CountryData.PINNED.toString()),
        port);
  }

  /** The users in the container are others than the one that runs the test. */
  private static void readableForTheContainer(Path plugins) throws Exception {
    Files.setPosixFilePermissions(plugins, PosixFilePermissions.fromString("rwxr-xr-x"));
    try (Stream<Path> jars = Files.list(plugins)) {
      for (Path jar : jars.toList()) {
        Files.setPosixFilePermissions(jar, PosixFilePermissions.fromString("rw-r--r--"));
      }
    }
  }
}
