package io.github.khushkelowna.library.release;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.TimeUnit;

/**
 * Makes each change from {@code changes.yaml} in a copy of the repository and records what every
 * kind of test says about it. The journeys, with real services running, decide who is really hurt.
 */
final class Experiment {
  private static final String JOURNEYS =
      "io.github.khushkelowna.library.journeys.LibraryJourneyTest";
  private static final long BUILD_LIMIT_MINUTES = 5;

  private final Workspace released;
  private final Path work;

  Experiment(Workspace released, Path work) {
    this.released = released;
    this.work = work;
  }

  /** What each kind of test said about one change. */
  record Result(String id, boolean ownTestsPass, ReleaseCheck.Outcome contracts, Harm journeys) {

    boolean asExpected(Change change) {
      return ownTestsPass
          && contracts.plan().blocked() == change.kind().shouldBeBlocked()
          && journeys.plan().blocked() == change.kind().hurts();
    }
  }

  /** Which journeys fail, for every set of services that could be new at some point. */
  record Harm(ReleasePlan plan, List<Step> steps) {}

  /** One moment during the release. */
  record Step(Set<String> newServices, List<String> failedJourneys) {}

  Result run(Change change) throws IOException {
    Workspace candidate = new Workspace(work.resolve(change.id()));
    Trees.delete(candidate.root());
    copyRepository(candidate);
    for (Change.Edit edit : change.edits()) {
      Path file = candidate.root().resolve(edit.file());
      Files.writeString(file, edit.applyTo(Files.readString(file)));
    }
    ContractFiles.clearWritten(candidate, change.services());
    boolean ownTestsPass = build(candidate, change);
    if (!ownTestsPass) {
      throw new IOException(
          "%s: the team's own tests fail. See %s".formatted(change.id(), log(candidate)));
    }
    ContractFiles.publish(candidate, change.services());
    ReleaseCheck.Outcome contracts = ReleaseCheck.run(released, candidate);
    if (!contracts.changed().equals(new TreeSet<>(change.services()))) {
      throw new IOException(change.id() + " really changed " + contracts.changed());
    }
    Harm journeys = journeys(candidate, change);
    Trees.delete(candidate.root());
    return new Result(change.id(), true, contracts, journeys);
  }

  private void copyRepository(Workspace candidate) throws IOException {
    Files.createDirectories(candidate.root());
    Files.copy(released.root().resolve("pom.xml"), candidate.root().resolve("pom.xml"));
    // Maven reads every module's pom, even when it builds only one of them.
    for (String module : List.of("journeys", "release-check")) {
      Path pom = candidate.root().resolve(module).resolve("pom.xml");
      Files.createDirectories(pom.getParent());
      Files.copy(released.root().resolve(module).resolve("pom.xml"), pom);
    }
    for (String part : List.of("services", "contracts")) {
      Trees.copy(released.root().resolve(part), candidate.root().resolve(part));
    }
  }

  /** Builds the changed services and runs their own tests, without the contracts of others. */
  private boolean build(Workspace candidate, Change change) throws IOException {
    List<String> command = new ArrayList<>();
    command.addAll(List.of("mvn", "--batch-mode", "--offline", "package"));
    command.add("-Dtest=!" + Workspace.PROVIDER_TEST);
    command.add("-Dmaven.multiModuleProjectDirectory=" + candidate.root());
    command.add("--projects");
    command.add(String.join(",", change.services().stream().map(s -> "services/" + s).toList()));
    Process process =
        new ProcessBuilder(command)
            .directory(candidate.root().toFile())
            .redirectErrorStream(true)
            .redirectOutput(log(candidate).toFile())
            .start();
    try {
      if (!process.waitFor(BUILD_LIMIT_MINUTES, TimeUnit.MINUTES)) {
        throw new IOException(change.id() + " did not build in time");
      }
      return process.exitValue() == 0;
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new InterruptedIOException("Interrupted while building " + change.id());
    } finally {
      process.destroy();
    }
  }

  private static Path log(Workspace candidate) {
    return candidate.root().resolve("build.log");
  }

  private Harm journeys(Workspace candidate, Change change) throws IOException {
    List<Step> steps = new ArrayList<>();
    ReleasePlan plan =
        ReleasePlanner.<IOException>plan(
            new TreeSet<>(change.services()),
            newServices -> {
              Map<String, String> directories = new HashMap<>();
              for (String service : released.services()) {
                Workspace workspace = newServices.contains(service) ? candidate : released;
                directories.put(service + ".dir", workspace.service(service).toString());
              }
              List<String> failed =
                  TestProcess.run(released.root().resolve("journeys"), JOURNEYS, directories)
                      .failures()
                      .stream()
                      .map(TestReport.TestCase::name)
                      .sorted()
                      .toList();
              steps.add(new Step(new TreeSet<>(newServices), failed));
              return failed.isEmpty();
            });
    return new Harm(plan, List.copyOf(steps));
  }
}
