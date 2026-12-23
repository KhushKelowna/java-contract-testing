package io.github.khushkelowna.library.loan;

import java.util.Optional;

/** What the loan service needs from the membership team. */
public interface Members {
  /** The statuses this service knows how to treat. */
  enum Status {
    ACTIVE,
    SUSPENDED
  }

  /** The only parts of a member this service reads. */
  record Member(Status status, int loanLimit) {}

  Optional<Member> find(String memberId);
}
