package io.github.khushkelowna.library.loan;

import java.net.http.HttpResponse;
import java.util.Optional;

/** Talks to catalog-service. */
public final class HttpCatalog implements Catalog {
  private final Upstream upstream;

  public HttpCatalog(String baseUrl) {
    this.upstream = new Upstream("catalog-service", baseUrl);
  }

  @Override
  public Optional<Book> find(String bookId) {
    HttpResponse<String> response = upstream.get("/books/" + bookId);
    return switch (response.statusCode()) {
      case 200 -> Optional.of(upstream.read(response, Book.class));
      case 404 -> Optional.empty();
      default -> throw upstream.unexpected(response);
    };
  }

  @Override
  public boolean checkOut(String bookId) {
    HttpResponse<String> response = upstream.post("/books/" + bookId + "/checkouts");
    return switch (response.statusCode()) {
      case 201 -> true;
      case 409 -> false;
      default -> throw upstream.unexpected(response);
    };
  }

  @Override
  public void checkIn(String bookId) {
    HttpResponse<String> response = upstream.post("/books/" + bookId + "/checkins");
    if (response.statusCode() != 200) {
      throw upstream.unexpected(response);
    }
  }
}
