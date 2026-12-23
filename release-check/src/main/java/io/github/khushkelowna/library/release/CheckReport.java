package io.github.khushkelowna.library.release;

import java.util.List;
import java.util.stream.Collectors;

/** Turns the outcome into the text shown on a pull request. */
final class CheckReport {
  private CheckReport() {}

  static String toMarkdown(ReleaseCheck.Outcome outcome) {
    StringBuilder text = new StringBuilder("## Release check\n\n");
    text.append(headline(outcome)).append("\n");
    if (!outcome.pairs().isEmpty()) {
      text.append("\n| Consumer | Provider | Examples | Result |\n| --- | --- | --- | --- |\n");
      for (PairResult result : outcome.pairs()) {
        Pair pair = result.pair();
        text.append(
            "| %s (%s) | %s (%s) | %d | %s |%n"
                .formatted(
                    pair.consumer(),
                    Pair.label(pair.consumerVersion()),
                    pair.provider(),
                    Pair.label(pair.providerVersion()),
                    result.examples(),
                    result.passed() ? "works" : "**breaks**"));
      }
    }
    List<PairResult> broken = outcome.pairs().stream().filter(pair -> !pair.passed()).toList();
    if (!broken.isEmpty()) {
      text.append("\n### What breaks\n");
      for (PairResult result : broken) {
        text.append("\n**%s**%n%n".formatted(capitalise(result.pair().toString())));
        for (PairResult.Problem problem : result.problems()) {
          text.append("- %s%n".formatted(problem.example()));
          problem.details().forEach(detail -> text.append("  - `%s`%n".formatted(detail)));
        }
      }
    }
    return text.toString();
  }

  static String headline(ReleaseCheck.Outcome outcome) {
    String changed = String.join(", ", outcome.changed());
    return switch (outcome.plan().verdict()) {
      case NOTHING_TO_RELEASE -> "No service changed, so there is nothing to check.";
      case SAFE -> "**Safe to release:** " + changed + ". No other service breaks.";
      case SAFE_IN_ORDER ->
          "**Safe to release in this order:** "
              + outcome.plan().order().stream().collect(Collectors.joining(", then "))
              + ". Another order breaks something on the way.";
      case BLOCKED ->
          "**Do not release:** "
              + changed
              + (outcome.changed().size() == 1
                  ? ". It does not work with the services around it."
                  : ". Services are released one at a time, and there is no order that works.");
    };
  }

  private static String capitalise(String text) {
    return Character.toUpperCase(text.charAt(0)) + text.substring(1);
  }
}
