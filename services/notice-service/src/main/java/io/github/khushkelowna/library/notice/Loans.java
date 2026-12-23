package io.github.khushkelowna.library.notice;

import java.time.LocalDate;
import java.util.List;

/** What the notice service needs from the lending team. */
public interface Loans {
  /** The only parts of a loan this service reads. */
  record Loan(String memberId, String bookId, LocalDate dueOn, int lateFeeCents) {}

  List<Loan> dueBefore(LocalDate day);
}
