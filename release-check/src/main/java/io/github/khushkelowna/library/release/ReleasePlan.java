package io.github.khushkelowna.library.release;

import java.util.List;

/** Whether, and in which order, the changed services can be released one at a time. */
public record ReleasePlan(Verdict verdict, List<String> order) {
  /** The answer to "can we release this?". */
  public enum Verdict {
    /** Nothing that another service depends on changed. */
    NOTHING_TO_RELEASE,
    /** Every order works. */
    SAFE,
    /** It works in the given order, and not in every order. */
    SAFE_IN_ORDER,
    /** Whatever goes first, something breaks. */
    BLOCKED
  }

  public boolean blocked() {
    return verdict == Verdict.BLOCKED;
  }
}
