package io.github.khushkelowna.library.release;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.khushkelowna.library.release.ReleasePlan.Verdict;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CheckReportTest {
  private static final Pair PAIR = new Pair("shop", Version.RELEASED, "stock", Version.NEW);

  @Test
  @DisplayName("REQ-REL-004: says who breaks, on which request and why")
  void blocked() {
    PairResult broken =
        new PairResult(PAIR, 3, List.of(new PairResult.Problem("a count", List.of("no count"))));

    String text =
        CheckReport.toMarkdown(
            new ReleaseCheck.Outcome(
                Set.of("stock"), new ReleasePlan(Verdict.BLOCKED, List.of()), List.of(broken)));

    assertThat(text)
        .contains("**Do not release:** stock.")
        .contains("| shop (released) | stock (new) | 3 | **breaks** |")
        .contains("**Released shop with new stock**")
        .contains("- a count")
        .contains("`no count`");
  }

  @Test
  @DisplayName("REQ-REL-004: gives the order when only one works")
  void ordered() {
    String text =
        CheckReport.headline(
            new ReleaseCheck.Outcome(
                Set.of("shop", "stock"),
                new ReleasePlan(Verdict.SAFE_IN_ORDER, List.of("stock", "shop")),
                List.of()));

    assertThat(text).contains("in this order:** stock, then shop.");
  }

  @Test
  @DisplayName("REQ-REL-004: does not list problems when there are none")
  void safe() {
    String text =
        CheckReport.toMarkdown(
            new ReleaseCheck.Outcome(
                Set.of("stock"),
                new ReleasePlan(Verdict.SAFE, List.of("stock")),
                List.of(new PairResult(PAIR, 3, List.of()))));

    assertThat(text)
        .contains("**Safe to release:** stock.", "works |")
        .doesNotContain("What breaks");
  }
}
