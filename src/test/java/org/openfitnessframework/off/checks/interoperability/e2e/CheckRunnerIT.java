package org.openfitnessframework.off.checks.interoperability.e2e;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.openfitnessframework.off.core.jose.VerifiedReport;

/**
 * The sample plug-in in the released image: {@code ofe serve} hands the check to {@code ofe
 * runner}, which runs it with the restrictions the engine documents (PROJ-3 AC-21 to AC-23). This
 * test guards the use of the engine's SQLite library in the check runner.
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
    assumeTrue(
        Boolean.getBoolean("ofe.e2e.runner"),
        "needs Docker: runs in the CI job \"Check runner (Docker)\", or locally with ./mvnw verify"
            + " -Dofe.e2e.runner=true");
    Path file = GeoPackages.marked(dir.resolve("things.gpkg"), 1000);
    CommandLine ofe = new CommandLine(Files.createDirectories(dir.resolve("ofe")));
    VerifiedReport commandLine = ofe.reports().verify(ofe.assess(file, null).jws());

    readableForTheContainer(ofe.plugins());
    int port = Services.freePort();
    try (TestGateway gateway = new TestGateway();
        TestHttps data =
            new TestHttps(Files.createDirectories(dir.resolve("tls")), "/things.gpkg", file);
        Services services =
            new Services(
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
                    ofe.plugins().toString()),
                port)) {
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
