package io.github.khushkelowna.library.loan;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** Loans held in memory. */
public final class LoanStore {
  private final Map<String, Loan> loans = new TreeMap<>();

  /** Two late loans, one due today and one not due yet. */
  public static LoanStore withDemoLoans(LocalDate today) {
    LoanStore store = new LoanStore();
    store.put(new Loan("l1", "m1", "b3", today.minusDays(6), Loan.Status.OPEN));
    store.put(new Loan("l2", "m4", "b4", today.minusDays(1), Loan.Status.OPEN));
    store.put(new Loan("l3", "m3", "b4", today, Loan.Status.OPEN));
    store.put(new Loan("l4", "m3", "b2", today.plusDays(9), Loan.Status.OPEN));
    return store;
  }

  public synchronized void put(Loan loan) {
    loans.put(loan.id(), loan);
  }

  public synchronized void clear() {
    loans.clear();
  }

  public synchronized Optional<Loan> find(String id) {
    return Optional.ofNullable(loans.get(id));
  }

  public synchronized Loan open(String memberId, String bookId, LocalDate dueOn) {
    Loan loan = new Loan("l" + (loans.size() + 1), memberId, bookId, dueOn, Loan.Status.OPEN);
    put(loan);
    return loan;
  }

  public synchronized long countOpen(String memberId) {
    return loans.values().stream()
        .filter(loan -> loan.isOpen() && loan.memberId().equals(memberId))
        .count();
  }

  /** Open loans due before the given day, longest overdue first. */
  public synchronized List<Loan> openDueBefore(LocalDate day) {
    return loans.values().stream()
        .filter(loan -> loan.isOpen() && loan.dueOn().isBefore(day))
        .sorted(Comparator.comparing(Loan::dueOn))
        .toList();
  }
}
