package io.github.khushkelowna.library.catalog;

/** A book as the catalog API returns it. */
public record Book(
    String id, String title, String author, String shelf, int copiesAvailable, int loanDays) {

  Book withCopies(int copies) {
    return new Book(id, title, author, shelf, copies, loanDays);
  }
}
