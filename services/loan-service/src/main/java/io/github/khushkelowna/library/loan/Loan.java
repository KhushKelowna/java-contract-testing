package io.github.khushkelowna.library.loan;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** One copy of a book lent to one member. */
public record Loan(String id, String memberId, String bookId, LocalDate dueOn, Status status) {
  static final int LATE_FEE_CENTS_PER_DAY = 25;

  /** Whether the book is still out. */
  public enum Status {
    OPEN,
    RETURNED
  }

  boolean isOpen() {
    return status == Status.OPEN;
  }

  Loan returned() {
    return new Loan(id, memberId, bookId, dueOn, Status.RETURNED);
  }

  /** The fee owed today: 25 cents for every full day after the due date. */
  int lateFeeCents(LocalDate today) {
    long daysLate = Math.max(0, ChronoUnit.DAYS.between(dueOn, today));
    return isOpen() ? Math.toIntExact(daysLate * LATE_FEE_CENTS_PER_DAY) : 0;
  }
}
