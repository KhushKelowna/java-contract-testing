package io.github.khushkelowna.library.loan;

import java.util.Optional;

/** What the loan service needs from the catalog team. */
public interface Catalog {
  /** The only part of a book this service reads. */
  record Book(int loanDays) {}

  Optional<Book> find(String bookId);

  /** Takes one copy. Returns false when every copy is on loan. */
  boolean checkOut(String bookId);

  void checkIn(String bookId);
}
