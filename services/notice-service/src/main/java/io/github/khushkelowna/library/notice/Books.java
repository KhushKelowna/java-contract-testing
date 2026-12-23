package io.github.khushkelowna.library.notice;

/** What the notice service needs from the catalog team. */
public interface Books {
  /** The only part of a book this service reads. */
  record Book(String title) {}

  Book get(String bookId);
}
