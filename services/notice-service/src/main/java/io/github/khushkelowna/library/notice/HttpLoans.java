package io.github.khushkelowna.library.notice;

import java.time.LocalDate;
import java.util.List;

/** Talks to loan-service. */
public final class HttpLoans implements Loans {
  private final Upstream upstream;

  /** The body of a list of loans. */
  record LoanList(List<Loan> loans) {}

  public HttpLoans(String baseUrl) {
    this.upstream = new Upstream("loan-service", baseUrl);
  }

  @Override
  public List<Loan> dueBefore(LocalDate day) {
    return upstream.get("/loans?dueBefore=" + day, LoanList.class).loans();
  }
}
