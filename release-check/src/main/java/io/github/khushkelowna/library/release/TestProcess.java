package io.github.khushkelowna.library.release;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/** Runs one test class of a built module in a process of its own, without rebuilding the module. */
final class TestProcess {
  private static final long LIMIT_MINUTES = 3;

  private TestProcess() {}

  static TestReport run(Path module, String testClass, Map<String, String> properties)
      throws IOException {
    Path reports = Files.createTempDirectory("release-check");
    try {
      return run(module, testClass, properties, reports);
    } finally {
      Trees.delete(reports);
    }
  }

  private static TestReport run(
      Path module, String testClass, Map<String, String> properties, Path reports)
      throws IOException {
    Path log = reports.resolve("output.log");
    List<String> command = new ArrayList<>();
    command.add(Path.of(System.getProperty("java.home"), "bin", "java").toString());
    command.add("-XX:TieredStopAtLevel=1");
    command.add("-Dorg.slf4j.simpleLogger.defaultLogLevel=error");
    properties.forEach((name, value) -> command.add("-D" + name + "=" + value));
    command.add("-cp");
    command.add(classPath(module));
    command.add("org.junit.platform.console.ConsoleLauncher");
    command.addAll(List.of("execute", "--select-class", testClass, "--details", "none"));
    command.addAll(List.of("--reports-dir", reports.toString()));

    ProcessBuilder builder =
        new ProcessBuilder(command)
            .directory(module.toFile())
            .redirectErrorStream(true)
            .redirectOutput(log.toFile());
    builder.environment().put("pact_do_not_track", "true");
    Process process = builder.start();
    try {
      if (!process.waitFor(LIMIT_MINUTES, TimeUnit.MINUTES)) {
        throw new IOException(testClass + " did not finish within " + LIMIT_MINUTES + " minutes");
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new InterruptedIOException("Interrupted while running " + testClass);
    } finally {
      process.destroy();
    }
    Path report = reports.resolve("TEST-junit-jupiter.xml");
    TestReport result =
        Files.exists(report)
            ? TestReport.parse(Files.readString(report))
            : new TestReport(List.of());
    if (result.tests().isEmpty()) {
      throw new IOException(
          testClass + " ran no tests in " + module + ":\n" + Files.readString(log));
    }
    return result;
  }

  private static String classPath(Path module) throws IOException {
    Path target = module.resolve("target");
    Path file = target.resolve("test.classpath");
    if (!Files.exists(file)) {
      throw new IOException(module + " is not built. Run: mvn package -DskipTests");
    }
    return String.join(
        System.getProperty("path.separator"),
        target.resolve("test-classes").toString(),
        target.resolve("classes").toString(),
        Files.readString(file).strip());
  }
}
