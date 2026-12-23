package io.github.khushkelowna.library.loan;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** The catalog as this team believes it behaves. The contract tests check that belief. */
final class FakeCatalog implements Catalog {
  private final Map<String, Integer> copies = new HashMap<>(Map.of("b1", 1, "b4", 0));

  @Override
  public Optional<Book> find(String bookId) {
    return copies.containsKey(bookId) ? Optional.of(new Book(21)) : Optional.empty();
  }

  @Override
  public boolean checkOut(String bookId) {
    if (copies.get(bookId) == 0) {
      return false;
    }
    copies.merge(bookId, -1, Integer::sum);
    return true;
  }

  @Override
  public void checkIn(String bookId) {
    copies.merge(bookId, 1, Integer::sum);
  }
}
