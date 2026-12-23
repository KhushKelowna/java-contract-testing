package io.github.khushkelowna.library.loan;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.javalin.Javalin;
import io.javalin.http.Context;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** The lending team's API: who has which book, until when, and what they owe. */
public final class LoanApp {
  private static final ObjectMapper JSON = new ObjectMapper();

  private final LoanStore store;
  private final Catalog catalog;
  private final Members members;
  private final Clock clock;

  private LoanApp(LoanStore store, Catalog catalog, Members members, Clock clock) {
    this.store = store;
    this.catalog = catalog;
    this.members = members;
    this.clock = clock;
  }

  /** The body of a request to borrow a book. */
  record LoanRequest(String memberId, String bookId) {
    boolean isValid() {
      return isId(memberId) && isId(bookId);
    }

    private static boolean isId(String value) {
      return value != null && value.matches("[A-Za-z0-9-]+");
    }
  }

  public static void main(String[] args) {
    LocalDate today = LocalDate.parse(System.getenv("LIBRARY_TODAY"));
    Clock clock = Clock.fixed(today.atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC);
    create(
            LoanStore.withDemoLoans(today),
            new HttpCatalog(System.getenv("CATALOG_URL")),
            new HttpMembers(System.getenv("MEMBER_URL")),
            clock)
        .start(Integer.parseInt(System.getenv("PORT")));
  }

  public static Javalin create(LoanStore store, Catalog catalog, Members members, Clock clock) {
    LoanApp app = new LoanApp(store, catalog, members, clock);
    return Javalin.create(
        config -> {
          config.startup.showJavalinBanner = false;
          config.routes.get("/health", ctx -> ctx.json(Map.of("status", "UP")));
          config.routes.post("/loans", app::borrow);
          config.routes.get("/loans", app::listDueBefore);
          config.routes.get("/loans/{id}", app::get);
          config.routes.post("/loans/{id}/return", app::giveBack);
          config.routes.exception(
              JsonProcessingException.class,
              (e, ctx) -> error(ctx, 400, "INVALID_REQUEST", "The request body is not valid"));
          config.routes.exception(
              UpstreamException.class,
              (e, ctx) -> error(ctx, 502, "UPSTREAM_ERROR", e.getMessage()));
        });
  }

  private void borrow(Context ctx) throws JsonProcessingException {
    LoanRequest request = JSON.readValue(ctx.body(), LoanRequest.class);
    if (request == null || !request.isValid()) {
      error(ctx, 400, "INVALID_REQUEST", "A memberId and a bookId are required");
      return;
    }
    Optional<Members.Member> member = members.find(request.memberId());
    if (member.isEmpty()) {
      error(ctx, 404, "MEMBER_NOT_FOUND", "There is no member with this id");
      return;
    }
    if (member.get().status() == Members.Status.SUSPENDED) {
      error(ctx, 409, "MEMBER_SUSPENDED", "This member may not borrow at the moment");
      return;
    }
    if (store.countOpen(request.memberId()) >= member.get().loanLimit()) {
      error(
          ctx, 409, "LOAN_LIMIT_REACHED", "This member already has all the books they may borrow");
      return;
    }
    Optional<Catalog.Book> book = catalog.find(request.bookId());
    if (book.isEmpty()) {
      error(ctx, 404, "BOOK_NOT_FOUND", "There is no book with this id");
      return;
    }
    if (!catalog.checkOut(request.bookId())) {
      error(ctx, 409, "NO_COPIES", "Every copy of this book is on loan");
      return;
    }
    LocalDate dueOn = today().plusDays(book.get().loanDays());
    Loan loan = store.open(request.memberId(), request.bookId(), dueOn);
    ctx.status(201).header("Location", "/loans/" + loan.id()).json(toJson(loan));
  }

  private void listDueBefore(Context ctx) {
    Optional<LocalDate> day = parseDay(ctx.queryParam("dueBefore"));
    if (day.isEmpty()) {
      error(ctx, 400, "INVALID_REQUEST", "dueBefore must be a date such as 2026-03-16");
      return;
    }
    List<Map<String, Object>> loans =
        store.openDueBefore(day.get()).stream().map(this::toJson).toList();
    ctx.json(Map.of("loans", loans));
  }

  private void get(Context ctx) {
    Optional<Loan> loan = store.find(ctx.pathParam("id"));
    if (loan.isEmpty()) {
      loanNotFound(ctx);
      return;
    }
    ctx.json(toJson(loan.get()));
  }

  private void giveBack(Context ctx) {
    Optional<Loan> loan = store.find(ctx.pathParam("id"));
    if (loan.isEmpty()) {
      loanNotFound(ctx);
      return;
    }
    if (!loan.get().isOpen()) {
      error(ctx, 409, "ALREADY_RETURNED", "This book was already returned");
      return;
    }
    catalog.checkIn(loan.get().bookId());
    Loan returned = loan.get().returned();
    store.put(returned);
    ctx.json(toJson(returned));
  }

  private Map<String, Object> toJson(Loan loan) {
    Map<String, Object> json = new LinkedHashMap<>();
    json.put("id", loan.id());
    json.put("memberId", loan.memberId());
    json.put("bookId", loan.bookId());
    json.put("dueOn", loan.dueOn().toString());
    json.put("status", loan.status());
    json.put("lateFeeCents", loan.lateFeeCents(today()));
    return json;
  }

  private LocalDate today() {
    return LocalDate.now(clock);
  }

  private static Optional<LocalDate> parseDay(String value) {
    try {
      return Optional.ofNullable(value).map(LocalDate::parse);
    } catch (DateTimeParseException e) {
      return Optional.empty();
    }
  }

  private static void loanNotFound(Context ctx) {
    error(ctx, 404, "LOAN_NOT_FOUND", "There is no loan with this id");
  }

  private static void error(Context ctx, int status, String code, String message) {
    ctx.status(status).json(Map.of("error", code, "message", message));
  }
}
