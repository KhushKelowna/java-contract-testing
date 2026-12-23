package io.github.khushkelowna.library.release;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** The command line. */
public final class Main {
  private static final ObjectMapper JSON =
      JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT).build();
  private static final Path RESULTS = Path.of("results/experiment.json");
  private static final String USAGE =
      """
      Usage: java -jar release-check/target/release-check.jar <command>

        contracts [--check]            copy the contracts the tests wrote to contracts/,
                                       or fail when they differ
        check --released <dir> [--new <dir>] [--report <file>]
                                       can the new version be released?
        experiment [--check] [--only <id,id>] [--jobs <n>]
                                       try every change in changes.yaml and save the results,
                                       or fail when they differ from the saved ones
        site                           build the results page into dist/
      """;

  private Main() {}

  public static void main(String[] args) throws Exception {
    System.exit(run(args));
  }

  private static int run(String[] args) throws Exception {
    Workspace here = new Workspace(Path.of(""));
    try {
      Options options = Options.parse(args);
      return switch (options.command()) {
        case "contracts" -> contracts(here, options);
        case "check" -> check(here, options);
        case "experiment" -> experiment(here, options);
        case "site" -> {
          Site.build(here, readChanges(here), readResults(here));
          yield 0;
        }
        default -> throw new IllegalArgumentException("Unknown command: " + options.command());
      };
    } catch (IllegalArgumentException e) {
      System.err.println(e.getMessage() + "\n\n" + USAGE);
      return 2;
    }
  }

  private static int contracts(Workspace here, Options options) throws IOException {
    options.allow("check");
    if (!options.has("check")) {
      ContractFiles.publish(here);
      return 0;
    }
    if (ContractFiles.written(here).equals(ContractFiles.published(here))) {
      System.out.println("contracts/ matches what the consumer tests need.");
      return 0;
    }
    System.err.println("contracts/ is out of date. Run the `contracts` command and commit it.");
    return 1;
  }

  private static int check(Workspace here, Options options) throws IOException {
    options.allow("released", "new", "report");
    Workspace released = new Workspace(Path.of(options.require("released")));
    Workspace candidate = options.get("new").map(Path::of).map(Workspace::new).orElse(here);
    ReleaseCheck.Outcome outcome = ReleaseCheck.run(released, candidate);
    String report = CheckReport.toMarkdown(outcome);
    System.out.println(report);
    if (options.get("report").isPresent()) {
      Files.writeString(Path.of(options.require("report")), report);
    }
    return outcome.plan().blocked() ? 1 : 0;
  }

  private static int experiment(Workspace here, Options options)
      throws IOException, InterruptedException {
    options.allow("check", "only", "jobs");
    List<Change> changes = readChanges(here);
    List<String> only = options.get("only").map(ids -> List.of(ids.split(","))).orElse(List.of());
    List<Change> chosen =
        changes.stream().filter(c -> only.isEmpty() || only.contains(c.id())).toList();
    if (!only.isEmpty() && chosen.size() != only.size()) {
      throw new IllegalArgumentException("--only names a change that is not in changes.yaml");
    }
    Map<String, Experiment.Result> results = runAll(here, chosen, options.number("jobs", 2));

    boolean ok = results.size() == chosen.size();
    for (Change change : chosen) {
      Experiment.Result result = results.get(change.id());
      if (result != null && !result.asExpected(change)) {
        System.err.println(change.id() + " did not behave as changes.yaml says");
        ok = false;
      }
    }
    Path file = here.root().resolve(RESULTS);
    Map<String, Experiment.Result> saved = Files.exists(file) ? readResults(here) : new TreeMap<>();
    if (options.has("check")) {
      for (var entry : results.entrySet()) {
        if (!entry.getValue().equals(saved.get(entry.getKey()))) {
          System.err.println(entry.getKey() + " differs from " + RESULTS);
          ok = false;
        }
      }
    } else {
      saved.keySet().retainAll(changes.stream().map(Change::id).toList());
      saved.putAll(results);
      Files.createDirectories(file.getParent());
      Files.writeString(file, JSON.writeValueAsString(saved) + "\n");
    }
    return ok ? 0 : 1;
  }

  private static Map<String, Experiment.Result> runAll(
      Workspace here, List<Change> changes, int jobs) throws InterruptedException {
    Experiment experiment = new Experiment(here, here.root().resolve(".work"));
    Map<String, Experiment.Result> results = new TreeMap<>();
    try (ExecutorService pool = Executors.newFixedThreadPool(jobs)) {
      List<Future<Experiment.Result>> running = new ArrayList<>();
      changes.forEach(change -> running.add(pool.submit(() -> experiment.run(change))));
      for (int i = 0; i < changes.size(); i++) {
        try {
          Experiment.Result result = running.get(i).get();
          results.put(result.id(), result);
          System.out.printf(
              "%-30s contracts: %-14s journeys: %s%n",
              result.id(), result.contracts().plan().verdict(), result.journeys().plan().verdict());
        } catch (ExecutionException e) {
          System.err.println(changes.get(i).id() + ": " + e.getCause().getMessage());
        }
      }
    }
    return results;
  }

  private static List<Change> readChanges(Workspace here) throws IOException {
    return Change.parse(Files.readString(here.root().resolve("changes.yaml")));
  }

  private static TreeMap<String, Experiment.Result> readResults(Workspace here) throws IOException {
    return JSON.readValue(
        Files.readString(here.root().resolve(RESULTS)),
        JSON.getTypeFactory()
            .constructMapType(TreeMap.class, String.class, Experiment.Result.class));
  }
}
