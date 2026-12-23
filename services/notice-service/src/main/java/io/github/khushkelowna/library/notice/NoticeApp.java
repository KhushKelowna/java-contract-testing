package io.github.khushkelowna.library.notice;

import io.javalin.Javalin;
import io.javalin.http.Context;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** The notices team's API: the emails that go to members with late books. */
public final class NoticeApp {
  private final Loans loans;
  private final Members members;
  private final Books books;

  private NoticeApp(Loans loans, Members members, Books books) {
    this.loans = loans;
    this.members = members;
    this.books = books;
  }

  public static void main(String[] args) {
    create(
            new HttpLoans(System.getenv("LOAN_URL")),
            new HttpMembers(System.getenv("MEMBER_URL")),
            new HttpBooks(System.getenv("CATALOG_URL")))
        .start(Integer.parseInt(System.getenv("PORT")));
  }

  public static Javalin create(Loans loans, Members members, Books books) {
    NoticeApp app = new NoticeApp(loans, members, books);
    return Javalin.create(
        config -> {
          config.startup.showJavalinBanner = false;
          config.routes.get("/health", ctx -> ctx.json(Map.of("status", "UP")));
          config.routes.get("/reminders", app::reminders);
          config.routes.exception(
              UpstreamException.class,
              (e, ctx) -> error(ctx, 502, "UPSTREAM_ERROR", e.getMessage()));
        });
  }

  private void reminders(Context ctx) {
    Optional<LocalDate> day = parseDay(ctx.queryParam("on"));
    if (day.isEmpty()) {
      error(ctx, 400, "INVALID_REQUEST", "on must be a date such as 2026-03-16");
      return;
    }
    List<Reminder> reminders = loans.dueBefore(day.get()).stream().map(this::remind).toList();
    ctx.json(Map.of("reminders", reminders));
  }

  private Reminder remind(Loans.Loan loan) {
    return Reminder.of(loan, members.get(loan.memberId()), books.get(loan.bookId()));
  }

  private static Optional<LocalDate> parseDay(String value) {
    try {
      return Optional.ofNullable(value).map(LocalDate::parse);
    } catch (DateTimeParseException e) {
      return Optional.empty();
    }
  }

  private static void error(Context ctx, int status, String code, String message) {
    ctx.status(status).json(Map.of("error", code, "message", message));
  }
}
