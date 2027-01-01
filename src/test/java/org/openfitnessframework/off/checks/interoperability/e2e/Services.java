package org.openfitnessframework.off.checks.interoperability.e2e;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.jspecify.annotations.Nullable;
import org.openfitnessframework.off.core.json.JsonValue;
import org.openfitnessframework.off.core.json.OffJson;

/**
 * {@code ofe serve} and {@code ofe runner} as one Compose project on the host's loopback, and the
 * job API of {@code ofe serve}.
 */
final class Services implements AutoCloseable {

  private static final HttpClient HTTP =
      HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

  /**
   * The result of a command.
   *
   * @param code the exit code, or -1 if it timed out
   * @param output standard output and error
   */
  record Result(int code, String output) {}

  private final Path work;
  private final Path file;
  private final String project;
  private final Map<String, String> environment;
  private final int port;
  private boolean started;

  /**
   * A project that is not started yet.
   *
   * @param work the working directory of the commands
   * @param file the Compose file
   * @param environment the variables the Compose file needs
   * @param port the port {@code ofe serve} listens on (loopback of the host)
   */
  Services(Path work, Path file, Map<String, String> environment, int port) {
    this.work = work;
    this.file = file.toAbsolutePath();
    this.project = "check-runner-" + UUID.randomUUID().toString().substring(0, 8);
    this.environment = Map.copyOf(environment);
    this.port = port;
  }

  /**
   * Starts the services and waits until Compose reports them healthy.
   *
   * @param timeout how long {@code docker compose up --wait} may take
   */
  void up(Duration timeout) {
    started = true;
    compose(
        timeout.plusMinutes(1),
        "up",
        "--detach",
        "--wait",
        "--wait-timeout",
        Long.toString(timeout.toSeconds()));
  }

  /**
   * A Compose command of this project; fails unless it exits 0.
   *
   * @param timeout the time limit
   * @param args the arguments after {@code docker compose --project-name … --file …}
   * @return its output
   */
  String compose(Duration timeout, String... args) {
    Result result = composeResult(timeout, args);
    if (result.code() != 0) {
      throw new AssertionError(
          "docker compose "
              + String.join(" ", args)
              + " exited "
              + result.code()
              + ":\n"
              + result.output());
    }
    return result.output();
  }

  /**
   * A Compose command of this project, whatever its exit.
   *
   * @param timeout the time limit
   * @param args the arguments after {@code docker compose --project-name … --file …}
   * @return its exit and output
   */
  Result composeResult(Duration timeout, String... args) {
    List<String> command =
        new ArrayList<>(
            List.of("docker", "compose", "--project-name", project, "--file", file.toString()));
    command.addAll(List.of(args));
    return execute(work, timeout, environment, command);
  }

  /**
   * The logs of both services.
   *
   * @return the logs, without colours
   */
  String logs() {
    return composeResult(Duration.ofMinutes(1), "logs", "--no-color").output();
  }

  /**
   * Waits until {@code /readyz} answers 200.
   *
   * @param timeout the time limit
   * @throws InterruptedException if interrupted
   */
  void awaitReady(Duration timeout) throws InterruptedException {
    long end = System.nanoTime() + timeout.toNanos();
    int last = -1;
    while (System.nanoTime() < end) {
      last = readyStatus();
      if (last == 200) {
        return;
      }
      Thread.sleep(1000);
    }
    throw new AssertionError("/readyz did not answer 200 (last status " + last + ")");
  }

  /**
   * The status of {@code /readyz}.
   *
   * @return the HTTP status, or -1 if nothing listens
   */
  int readyStatus() {
    try {
      return send("GET", "/readyz", null, null).statusCode();
    } catch (UncheckedIOException e) {
      return -1;
    }
  }

  /**
   * Assesses an order through the job API.
   *
   * @param order the order as JSON
   * @param token a bearer token that may submit jobs
   * @return the report
   */
  String assess(String order, String token) {
    HttpResponse<String> submitted = send("POST", "/v1/jobs", order, token);
    assertThat(submitted.statusCode()).as(submitted.body()).isEqualTo(202);
    String id = Reports.text(OffJson.parse(submitted.body().getBytes(UTF_8)).value(), "id");
    JsonValue job = await(id, token);
    assertThat(Reports.text(job, "status")).as(job.toString()).isEqualTo("succeeded");
    HttpResponse<String> report = send("GET", "/v1/jobs/" + id + "/report", null, token);
    assertThat(report.statusCode()).isEqualTo(200);
    return report.body();
  }

  /** Polls until the job has finished (at most five minutes). */
  private JsonValue await(String id, String token) {
    long end = System.nanoTime() + TimeUnit.MINUTES.toNanos(5);
    while (System.nanoTime() < end) {
      HttpResponse<String> response = send("GET", "/v1/jobs/" + id, null, token);
      assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
      JsonValue job = OffJson.parse(response.body().getBytes(UTF_8)).value();
      String status = Reports.text(job, "status");
      if (!status.equals("queued") && !status.equals("running")) {
        return job;
      }
      try {
        Thread.sleep(500);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw new IllegalStateException(e);
      }
    }
    throw new AssertionError("job " + id + " did not finish");
  }

  /**
   * One request to {@code ofe serve}.
   *
   * @param method the HTTP method
   * @param path the path
   * @param body a JSON body, or {@code null}
   * @param token a bearer token, or {@code null}
   * @return the response
   */
  HttpResponse<String> send(
      String method, String path, @Nullable String body, @Nullable String token) {
    HttpRequest.Builder request =
        HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
            .timeout(Duration.ofSeconds(30))
            .method(
                method,
                body == null
                    ? HttpRequest.BodyPublishers.noBody()
                    : HttpRequest.BodyPublishers.ofString(body));
    if (body != null) {
      request.header("Content-Type", "application/json");
    }
    if (token != null) {
      request.header("Authorization", "Bearer " + token);
    }
    try {
      return HTTP.send(request.build(), HttpResponse.BodyHandlers.ofString());
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(e);
    }
  }

  /** Prints the logs of both services and removes the project with its volumes. */
  @Override
  public void close() {
    if (!started) {
      return;
    }
    try {
      System.out.println("--- docker compose logs of " + project + "\n" + logs());
    } catch (RuntimeException | AssertionError e) {
      System.out.println("compose logs failed: " + e.getMessage());
    }
    compose(Duration.ofMinutes(2), "down", "--volumes", "--timeout", "10");
  }

  private static Result execute(
      Path dir, Duration timeout, Map<String, String> environment, List<String> command) {
    try {
      Path log = Files.createTempFile(dir, "command", ".log");
      ProcessBuilder builder =
          new ProcessBuilder(command)
              .directory(dir.toFile())
              .redirectErrorStream(true)
              .redirectOutput(log.toFile());
      builder.environment().putAll(environment);
      Process process = builder.start();
      boolean finished = process.waitFor(timeout.toSeconds(), TimeUnit.SECONDS);
      if (!finished) {
        process.destroyForcibly();
        process.waitFor(30, TimeUnit.SECONDS);
      }
      String output = Files.readString(log, UTF_8);
      Files.delete(log);
      return new Result(finished ? process.exitValue() : -1, output);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(e);
    }
  }

  /**
   * A free port on the loopback interface.
   *
   * @return the port
   * @throws IOException if no socket can be opened
   */
  static int freePort() throws IOException {
    try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
      return socket.getLocalPort();
    }
  }
}
