package io.github.khushkelowna.library.catalog;

import io.javalin.Javalin;
import io.javalin.http.Context;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** The catalog team's API: which books exist and how many copies are on the shelf. */
public final class CatalogApp {
  private final CatalogStore store;

  private CatalogApp(CatalogStore store) {
    this.store = store;
  }

  public static void main(String[] args) {
    create(CatalogStore.withDemoBooks()).start(Integer.parseInt(System.getenv("PORT")));
  }

  public static Javalin create(CatalogStore store) {
    CatalogApp app = new CatalogApp(store);
    return Javalin.create(
        config -> {
          config.startup.showJavalinBanner = false;
          config.routes.get("/health", ctx -> ctx.json(Map.of("status", "UP")));
          config.routes.get("/books", app::list);
          config.routes.get("/books/{id}", app::get);
          config.routes.post("/books/{id}/checkouts", app::checkOut);
          config.routes.post("/books/{id}/checkins", app::checkIn);
        });
  }

  private void list(Context ctx) {
    boolean onlyAvailable = "true".equals(ctx.queryParam("available"));
    List<Book> books =
        store.all().stream().filter(book -> !onlyAvailable || book.copiesAvailable() > 0).toList();
    ctx.json(Map.of("books", books));
  }

  private void get(Context ctx) {
    Optional<Book> book = store.find(ctx.pathParam("id"));
    if (book.isEmpty()) {
      bookNotFound(ctx);
      return;
    }
    ctx.json(book.get());
  }

  private void checkOut(Context ctx) {
    if (store.find(ctx.pathParam("id")).isEmpty()) {
      bookNotFound(ctx);
      return;
    }
    Optional<Book> book = store.checkOut(ctx.pathParam("id"));
    if (book.isEmpty()) {
      error(ctx, 409, "NO_COPIES", "Every copy of this book is on loan");
      return;
    }
    ctx.status(201).json(copies(book.get()));
  }

  private void checkIn(Context ctx) {
    Optional<Book> book = store.checkIn(ctx.pathParam("id"));
    if (book.isEmpty()) {
      bookNotFound(ctx);
      return;
    }
    ctx.json(copies(book.get()));
  }

  private static Map<String, Object> copies(Book book) {
    return Map.of("bookId", book.id(), "copiesAvailable", book.copiesAvailable());
  }

  private static void bookNotFound(Context ctx) {
    error(ctx, 404, "BOOK_NOT_FOUND", "There is no book with this id");
  }

  private static void error(Context ctx, int status, String code, String message) {
    ctx.status(status).json(Map.of("error", code, "message", message));
  }
}
