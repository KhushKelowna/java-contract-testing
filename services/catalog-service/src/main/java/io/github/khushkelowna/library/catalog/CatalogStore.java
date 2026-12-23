package io.github.khushkelowna.library.catalog;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** Books held in memory. Every change is atomic, so two readers cannot take the same last copy. */
public final class CatalogStore {
  private final Map<String, Book> books = new TreeMap<>();

  public static CatalogStore withDemoBooks() {
    CatalogStore store = new CatalogStore();
    store.put(new Book("b1", "The Hobbit", "J. R. R. Tolkien", "F-12", 3, 21));
    store.put(new Book("b2", "Dune", "Frank Herbert", "F-07", 1, 21));
    store.put(new Book("b3", "Cosmos", "Carl Sagan", "S-03", 2, 14));
    store.put(new Book("b4", "Emma", "Jane Austen", "F-01", 0, 21));
    return store;
  }

  public synchronized void put(Book book) {
    books.put(book.id(), book);
  }

  public synchronized void clear() {
    books.clear();
  }

  public synchronized List<Book> all() {
    return List.copyOf(books.values());
  }

  public synchronized Optional<Book> find(String id) {
    return Optional.ofNullable(books.get(id));
  }

  /** Takes one copy off the shelf, or returns empty when there is none left. */
  public synchronized Optional<Book> checkOut(String id) {
    return find(id).filter(book -> book.copiesAvailable() > 0).map(book -> changeCopies(book, -1));
  }

  public synchronized Optional<Book> checkIn(String id) {
    return find(id).map(book -> changeCopies(book, 1));
  }

  private Book changeCopies(Book book, int change) {
    Book changed = book.withCopies(book.copiesAvailable() + change);
    books.put(changed.id(), changed);
    return changed;
  }
}
