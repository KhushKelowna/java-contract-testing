package io.github.khushkelowna.library.notice;

import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** One email to a member whose book is late. */
public record Reminder(String to, String subject, String body) {
  private static final DateTimeFormatter DAY =
      DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH);

  static Reminder of(Loans.Loan loan, Members.Member member, Books.Book book) {
    return new Reminder(
        member.email(),
        "Please return " + book.title(),
        "Hi %s, %s was due on %s. Your late fee so far is %s."
            .formatted(
                member.name(),
                book.title(),
                DAY.format(loan.dueOn()),
                dollars(loan.lateFeeCents())));
  }

  static String dollars(int cents) {
    return "$%d.%02d".formatted(cents / 100, cents % 100);
  }
}
