package io.github.khushkelowna.library.release;

import java.util.List;
import java.util.Map;

/** Counts the results of the experiment. */
record Scoreboard(
    int changes,
    int harmful,
    int harmfulPassedOwnTests,
    int harmfulBlocked,
    int harmless,
    int harmlessBlocked) {

  static Scoreboard of(List<Change> changes, Map<String, Experiment.Result> results) {
    int harmful = 0;
    int harmfulPassedOwnTests = 0;
    int harmfulBlocked = 0;
    int harmlessBlocked = 0;
    for (Change change : changes) {
      Experiment.Result result = results.get(change.id());
      boolean blocked = result.contracts().plan().blocked();
      if (result.journeys().plan().blocked()) {
        harmful++;
        harmfulPassedOwnTests += result.ownTestsPass() ? 1 : 0;
        harmfulBlocked += blocked ? 1 : 0;
      } else {
        harmlessBlocked += blocked ? 1 : 0;
      }
    }
    return new Scoreboard(
        changes.size(),
        harmful,
        harmfulPassedOwnTests,
        harmfulBlocked,
        changes.size() - harmful,
        harmlessBlocked);
  }
}
