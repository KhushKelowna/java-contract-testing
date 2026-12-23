package io.github.khushkelowna.library.release;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Compares the version in production with the version a pull request wants to release. It runs
 * every mix of old and new services that would exist during the release, and checks their
 * contracts.
 */
public final class ReleaseCheck {
  private final Workspace released;
  private final Workspace candidate;
  private final Set<String> changedCode;
  private final Set<String> changedContracts;
  private final Set<String> changed;
  private final Map<String, Contract> releasedContracts;
  private final Map<String, Contract> newContracts;
  private final Map<Pair, PairResult> results = new LinkedHashMap<>();

  private ReleaseCheck(Workspace released, Workspace candidate) throws IOException {
    this.released = released;
    this.candidate = candidate;
    this.releasedContracts = byName(Contract.loadAll(released.contracts()));
    this.newContracts = byName(Contract.loadAll(candidate.contracts()));
    this.changedCode = changedCode();
    this.changedContracts = changedContracts();
    this.changed = new TreeSet<>(changedCode);
    changedContracts.forEach(name -> changed.add(contract(name).consumer()));
  }

  /** Everything the check found. */
  public record Outcome(Set<String> changed, ReleasePlan plan, List<PairResult> pairs) {}

  public static Outcome run(Workspace released, Workspace candidate) throws IOException {
    ReleaseCheck check = new ReleaseCheck(released, candidate);
    ReleasePlan plan = ReleasePlanner.<IOException>plan(check.changed, check::works);
    return new Outcome(check.changed, plan, List.copyOf(check.results.values()));
  }

  /** Whether every contract holds while exactly {@code step} runs its new version. */
  private boolean works(Set<String> step) throws IOException {
    boolean works = true;
    for (Pair pair : pairs(step)) {
      PairResult result = results.get(pair);
      if (result == null) {
        result = verify(pair);
        results.put(pair, result);
      }
      works &= result.passed();
    }
    return works;
  }

  /**
   * The pairs in this step that are not already running together in production. A consumer counts
   * as new when its contract changed, and a provider when its code did.
   */
  private List<Pair> pairs(Set<String> step) {
    List<Pair> pairs = new ArrayList<>();
    for (String name : contractNames()) {
      String consumer = contract(name).consumer();
      String provider = contract(name).provider();
      boolean newConsumer = step.contains(consumer) && changedContracts.contains(name);
      boolean newProvider = step.contains(provider) && changedCode.contains(provider);
      boolean needed = (newConsumer ? newContracts : releasedContracts).containsKey(name);
      if (needed && (newConsumer || newProvider)) {
        pairs.add(new Pair(consumer, version(newConsumer), provider, version(newProvider)));
      }
    }
    return pairs;
  }

  private static Version version(boolean isNew) {
    return isNew ? Version.NEW : Version.RELEASED;
  }

  private PairResult verify(Pair pair) throws IOException {
    Contract contract =
        (pair.consumerVersion() == Version.NEW ? newContracts : releasedContracts)
            .get(name(pair.consumer(), pair.provider()));
    // An unchanged provider behaves the same in both versions. The new copy of its tests knows how
    // to set up every example, including ones the consumer has just added.
    Workspace workspace =
        pair.providerVersion() == Version.NEW || !changedCode.contains(pair.provider())
            ? candidate
            : released;
    Path module = workspace.service(pair.provider());
    if (!Files.isDirectory(module)) {
      return PairResult.failed(
          pair, "any request", pair.provider() + " is not in production yet, or was removed");
    }
    Path directory = Files.createTempDirectory("contract");
    try {
      Files.copy(contract.file(), directory.resolve(contract.file().getFileName()));
      TestReport report =
          TestProcess.run(
              module,
              Workspace.providerTest(pair.provider()),
              Map.of("contracts.dir", directory.toString()));
      return toResult(pair, contract, report);
    } finally {
      Trees.delete(directory);
    }
  }

  static PairResult toResult(Pair pair, Contract contract, TestReport report) throws IOException {
    if (report.tests().size() != contract.interactions().size()) {
      throw new IOException(
          "%s: %d of %d examples were checked, so the result means nothing"
              .formatted(pair, report.tests().size(), contract.interactions().size()));
    }
    List<PairResult.Problem> problems =
        report.failures().stream()
            .map(
                test ->
                    new PairResult.Problem(
                        test.name().replaceFirst("^" + pair.consumer() + " - ", ""),
                        test.details()))
            .sorted(Comparator.comparing(PairResult.Problem::example))
            .toList();
    return new PairResult(pair, contract.interactions().size(), problems);
  }

  private Set<String> changedCode() throws IOException {
    Set<String> services = new TreeSet<>(released.services());
    services.addAll(candidate.services());
    Set<String> different = new TreeSet<>();
    for (String service : services) {
      if (!Trees.same(source(released, service), source(candidate, service))) {
        different.add(service);
      }
    }
    return different;
  }

  private static Path source(Workspace workspace, String service) {
    return workspace.service(service).resolve("src/main");
  }

  private Set<String> changedContracts() throws IOException {
    Set<String> different = new TreeSet<>();
    for (String name : contractNames()) {
      Contract before = releasedContracts.get(name);
      Contract after = newContracts.get(name);
      if (before == null || after == null || Files.mismatch(before.file(), after.file()) != -1) {
        different.add(name);
      }
    }
    return different;
  }

  private Set<String> contractNames() {
    Set<String> names = new TreeSet<>(releasedContracts.keySet());
    names.addAll(newContracts.keySet());
    return names;
  }

  /** Either version of a contract. Both have the same consumer and provider. */
  private Contract contract(String name) {
    return newContracts.getOrDefault(name, releasedContracts.get(name));
  }

  private static Map<String, Contract> byName(List<Contract> contracts) {
    Map<String, Contract> byName = new TreeMap<>();
    contracts.forEach(c -> byName.put(name(c.consumer(), c.provider()), c));
    return byName;
  }

  private static String name(String consumer, String provider) {
    return consumer + " > " + provider;
  }
}
