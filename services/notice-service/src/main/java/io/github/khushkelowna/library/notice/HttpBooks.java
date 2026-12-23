package io.github.khushkelowna.library.notice;

/** Talks to catalog-service. */
public final class HttpBooks implements Books {
  private final Upstream upstream;

  public HttpBooks(String baseUrl) {
    this.upstream = new Upstream("catalog-service", baseUrl);
  }

  @Override
  public Book get(String bookId) {
    return upstream.get("/books/" + bookId, Book.class);
  }
}
