package io.github.khushkelowna.library.journeys;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/** One service, started from its jar in a process of its own, as it would run in production. */
final class RunningService implements AutoCloseable {
  private static final Duration START_LIMIT = Duration.ofSeconds(60);

  private final String name;
  private final Process process;
  private final int port;

  private RunningService(String name, Process process, int port) {
    this.name = name;
    this.process = process;
    this.port = port;
  }

  /**
   * Starts a service. The property {@code <name>.dir} picks another build of it, which is how the
   * experiment runs one new service next to three released ones.
   */
  static RunningService start(String name, Map<String, String> settings) throws IOException {
    Path directory = Path.of(System.getProperty(name + ".dir", "../services/" + name));
    int port = freePort();
    Path java = Path.of(System.getProperty("java.home"), "bin", "java");
    ProcessBuilder builder =
        new ProcessBuilder(
                List.of(
                    java.toString(),
                    "-XX:TieredStopAtLevel=1",
                    "-Dorg.slf4j.simpleLogger.defaultLogLevel=warn",
                    "-jar",
                    directory.resolve("target/app.jar").toString()))
            .redirectErrorStream(true)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD);
    builder.environment().putAll(settings);
    builder.environment().put("PORT", String.valueOf(port));
    return new RunningService(name, builder.start(), port);
  }

  String url() {
    return "http://localhost:" + port;
  }

  int port() {
    return port;
  }

  void awaitReady() throws InterruptedException {
    HttpRequest health = HttpRequest.newBuilder(URI.create(url() + "/health")).build();
    Instant deadline = Instant.now().plus(START_LIMIT);
    try (HttpClient http = HttpClient.newHttpClient()) {
      while (Instant.now().isBefore(deadline) && process.isAlive()) {
        try {
          if (http.send(health, HttpResponse.BodyHandlers.discarding()).statusCode() == 200) {
            return;
          }
        } catch (IOException e) {
          // Not listening yet.
        }
        Thread.sleep(50);
      }
    }
    throw new IllegalStateException(name + " did not start");
  }

  @Override
  public void close() {
    process.destroy();
  }

  private static int freePort() {
    try (ServerSocket socket = new ServerSocket(0)) {
      return socket.getLocalPort();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
