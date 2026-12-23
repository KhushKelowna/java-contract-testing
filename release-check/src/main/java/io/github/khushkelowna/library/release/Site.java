package io.github.khushkelowna.library.release;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** Builds the results page from the changes and the recorded results. */
final class Site {
  private static final ObjectMapper JSON = new ObjectMapper();
  private static final String PLACEHOLDER = "{{DATA}}";

  private Site() {}

  /** Everything the page shows. */
  record Data(Scoreboard score, List<Item> changes) {}

  /** One change with its results. */
  @JsonInclude(JsonInclude.Include.NON_NULL)
  record Item(
      String id,
      Change.Kind kind,
      String title,
      List<String> services,
      String story,
      String impact,
      String why,
      String instead,
      ReleasePlan.Verdict verdict,
      List<String> order,
      boolean hurts,
      List<PairView> pairs,
      List<String> missedRoutes,
      List<String> failedJourneys,
      List<Diff> edits) {}

  /** A pair without nesting, for the page. */
  record PairView(
      String consumer,
      Version consumerVersion,
      String provider,
      Version providerVersion,
      List<PairResult.Problem> problems) {}

  /** The lines an edit takes out and puts in. */
  record Diff(String file, List<String> before, List<String> after) {}

  static void build(Workspace here, List<Change> changes, Map<String, Experiment.Result> results)
      throws IOException {
    for (Change change : changes) {
      if (!results.containsKey(change.id())) {
        throw new IOException(change.id() + " has no result. Run the experiment first");
      }
    }
    Path source = here.root().resolve("site");
    Path target = here.root().resolve("dist");
    Trees.delete(target);
    Trees.copy(source, target);
    Path page = target.resolve("index.html");
    Files.writeString(page, render(Files.readString(page), data(here, changes, results)));
  }

  static String render(String template, Data data) throws IOException {
    // "<" could end the script element early, so it is written as an escape.
    String json = JSON.writeValueAsString(data).replace("<", "\\u003c");
    return template.replace(PLACEHOLDER, json);
  }

  private static Data data(
      Workspace here, List<Change> changes, Map<String, Experiment.Result> results)
      throws IOException {
    List<Item> items = new ArrayList<>();
    for (Change change : changes) {
      items.add(item(here, change, results.get(change.id())));
    }
    return new Data(Scoreboard.of(changes, results), items);
  }

  private static Item item(Workspace here, Change change, Experiment.Result result)
      throws IOException {
    List<Diff> diffs = new ArrayList<>();
    for (Change.Edit edit : change.edits()) {
      if (edit.isProductionCode()) {
        diffs.add(diff(edit, Files.readString(here.root().resolve(edit.file()))));
      }
    }
    boolean hurts = result.journeys().plan().blocked();
    Set<String> failed = new TreeSet<>();
    if (hurts) {
      result.journeys().steps().forEach(step -> failed.addAll(step.failedJourneys()));
    }
    ReleasePlan plan = result.contracts().plan();
    return new Item(
        change.id(),
        change.kind(),
        change.title(),
        change.services(),
        change.story(),
        change.impact(),
        change.why(),
        change.instead(),
        plan.verdict(),
        plan.order(),
        hurts,
        result.contracts().pairs().stream().map(Site::view).toList(),
        missedRoutes(change),
        failed.stream().map(Site::withoutId).toList(),
        diffs);
  }

  private static PairView view(PairResult result) {
    Pair pair = result.pair();
    return new PairView(
        pair.consumer(),
        pair.consumerVersion(),
        pair.provider(),
        pair.providerVersion(),
        result.problems());
  }

  /** The connection a blind spot breaks without the check noticing. */
  private static List<String> missedRoutes(Change change) {
    if (change.hurts() == null) {
      return List.of();
    }
    return change.services().stream().map(provider -> change.hurts() + ">" + provider).toList();
  }

  private static String withoutId(String journey) {
    String text = journey.replaceFirst("^REQ-[A-Z]+-\\d+: ", "");
    return text.matches("m\\d.*")
        ? "Member " + text
        : Character.toUpperCase(text.charAt(0)) + text.substring(1);
  }

  /**
   * Widens an edit to whole lines, so it reads like a diff. Repeated edits show the first place.
   */
  static Diff diff(Change.Edit edit, String text) {
    int at = text.indexOf(edit.find());
    if (at < 0) {
      throw new IllegalArgumentException("The edit does not fit " + edit.file());
    }
    int start = text.lastIndexOf('\n', at) + 1;
    int end = text.indexOf('\n', at + edit.find().length());
    end = end < 0 ? text.length() : end;
    List<String> before = new ArrayList<>(lines(text.substring(start, end)));
    List<String> after =
        new ArrayList<>(lines(text.substring(start, end).replace(edit.find(), edit.replace())));
    // Lines that stay the same are not part of the change.
    while (!before.isEmpty() && !after.isEmpty() && before.getLast().equals(after.getLast())) {
      before.removeLast();
      after.removeLast();
    }
    while (!before.isEmpty() && !after.isEmpty() && before.getFirst().equals(after.getFirst())) {
      before.removeFirst();
      after.removeFirst();
    }
    return new Diff(edit.file(), before, after);
  }

  private static List<String> lines(String text) {
    return text.stripIndent().lines().filter(line -> !line.isBlank()).toList();
  }
}
