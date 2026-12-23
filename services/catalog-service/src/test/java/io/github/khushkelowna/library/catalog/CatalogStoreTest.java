package io.github.khushkelowna.library.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CatalogStoreTest {
  @Test
  @DisplayName("REQ-CAT-006: two readers can never take the same last copy")
  void lastCopyGoesToOneReader() throws Exception {
    CatalogStore store = new CatalogStore();
    store.put(new Book("b1", "Dune", "Frank Herbert", "F-07", 5, 21));

    try (var readers = Executors.newFixedThreadPool(16)) {
      var attempts =
          IntStream.range(0, 200)
              .mapToObj(i -> readers.submit(() -> store.checkOut("b1").isPresent()))
              .toList();
      int taken = 0;
      for (var attempt : attempts) {
        taken += attempt.get() ? 1 : 0;
      }
      assertThat(taken).isEqualTo(5);
    }
    assertThat(store.find("b1").orElseThrow().copiesAvailable()).isZero();
  }
}
