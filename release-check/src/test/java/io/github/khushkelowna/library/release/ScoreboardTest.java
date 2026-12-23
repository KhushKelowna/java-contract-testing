package io.github.khushkelowna.library.release;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.khushkelowna.library.release.Change.Kind;
import io.github.khushkelowna.library.release.ReleasePlan.Verdict;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ScoreboardTest {
  @Test
  @DisplayName("REQ-EXP-004: counts by what the journeys measured, not by what we expected")
  void countsMeasuredHarm() {
    List<Change> changes =
        List.of(
            change("caught", Kind.BREAKING),
            change("missed", Kind.BREAKING),
            change("fine", Kind.BREAKING),
            change("false-alarm", Kind.HARMLESS));
    Map<String, Experiment.Result> results =
        Map.of(
            "caught", result("caught", true, true),
            "missed", result("missed", false, true),
            "fine", result("fine", false, false),
            "false-alarm", result("false-alarm", true, false));

    assertThat(Scoreboard.of(changes, results)).isEqualTo(new Scoreboard(4, 2, 2, 1, 2, 1));
  }

  @Test
  @DisplayName("REQ-EXP-003: a result has to match what changes.yaml says about it")
  void comparesWithExpectation() {
    assertThat(result("a", true, true).asExpected(change("a", Kind.BREAKING))).isTrue();
    assertThat(result("a", false, true).asExpected(change("a", Kind.BREAKING))).isFalse();
    assertThat(result("a", false, false).asExpected(change("a", Kind.HARMLESS))).isTrue();
    assertThat(result("a", true, false).asExpected(change("a", Kind.HARMLESS))).isFalse();
    assertThat(result("a", false, true).asExpected(change("a", Kind.BLIND_SPOT))).isTrue();
    assertThat(result("a", true, true).asExpected(change("a", Kind.BLIND_SPOT))).isFalse();
  }

  private static Change change(String id, Kind kind) {
    return new Change(id, kind, id, List.of("stock"), "", "", "", "", "", List.of());
  }

  private static Experiment.Result result(String id, boolean blocked, boolean hurts) {
    return new Experiment.Result(
        id,
        true,
        new ReleaseCheck.Outcome(Set.of("stock"), plan(blocked), List.of()),
        new Experiment.Harm(plan(hurts), List.of()));
  }

  private static ReleasePlan plan(boolean blocked) {
    return blocked
        ? new ReleasePlan(Verdict.BLOCKED, List.of())
        : new ReleasePlan(Verdict.SAFE, List.of("stock"));
  }
}
