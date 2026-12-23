package io.github.khushkelowna.library.release;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.khushkelowna.library.release.ReleasePlan.Verdict;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ReleasePlannerTest {
  @Test
  @DisplayName("REQ-REL-001: nothing changed means nothing to release")
  void nothingChanged() {
    assertThat(ReleasePlanner.plan(Set.of(), step -> false))
        .isEqualTo(new ReleasePlan(Verdict.NOTHING_TO_RELEASE, List.of()));
  }

  @Test
  @DisplayName("REQ-REL-003: a change that breaks nothing is safe")
  void safe() {
    assertThat(ReleasePlanner.plan(Set.of("b", "a"), step -> true))
        .isEqualTo(new ReleasePlan(Verdict.SAFE, List.of("a", "b")));
  }

  @Test
  @DisplayName("REQ-REL-003: finds the order when the provider has to go first")
  void safeInOrder() {
    ReleasePlan plan =
        ReleasePlanner.plan(
            Set.of("consumer", "provider"),
            step -> !step.contains("consumer") || step.contains("provider"));

    assertThat(plan)
        .isEqualTo(new ReleasePlan(Verdict.SAFE_IN_ORDER, List.of("provider", "consumer")));
  }

  @Test
  @DisplayName("REQ-REL-003: blocks two sides that only work together")
  void blockedBothWays() {
    ReleasePlan plan = ReleasePlanner.plan(Set.of("a", "b"), step -> step.size() == 2);

    assertThat(plan.verdict()).isEqualTo(Verdict.BLOCKED);
    assertThat(plan.order()).isEmpty();
  }

  @Test
  @DisplayName("REQ-REL-003: every step has to work, not just the last one")
  void brokenEnd() {
    ReleasePlan plan = ReleasePlanner.plan(Set.of("a", "b"), step -> step.size() == 1);

    assertThat(plan.blocked()).isTrue();
  }

  @Test
  @DisplayName("REQ-REL-003: finds the only working order of three services")
  void onlyOrderOfThree() {
    Set<Set<String>> working = Set.of(Set.of("c"), Set.of("c", "a"), Set.of("a", "b", "c"));

    assertThat(ReleasePlanner.plan(Set.of("a", "b", "c"), working::contains))
        .isEqualTo(new ReleasePlan(Verdict.SAFE_IN_ORDER, List.of("c", "a", "b")));
  }

  @Test
  @DisplayName("REQ-REL-003: checks each mix of versions once")
  void checksOnce() {
    List<Set<String>> checked = new ArrayList<>();
    ReleasePlanner.plan(Set.of("a", "b", "c"), checked::add);

    assertThat(checked).hasSize(7).doesNotHaveDuplicates();
  }
}
