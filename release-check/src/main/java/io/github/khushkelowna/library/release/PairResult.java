package io.github.khushkelowna.library.release;

import java.util.List;

/** What happened when a provider was asked to honour a consumer's contract. */
public record PairResult(Pair pair, int examples, List<Problem> problems) {

  /** One example request that the provider no longer answers as the consumer needs. */
  public record Problem(String example, List<String> details) {}

  public boolean passed() {
    return problems.isEmpty();
  }

  static PairResult failed(Pair pair, String example, String detail) {
    return new PairResult(pair, 0, List.of(new Problem(example, List.of(detail))));
  }
}
