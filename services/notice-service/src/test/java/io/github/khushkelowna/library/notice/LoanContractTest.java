package io.github.khushkelowna.library.notice;

import static au.com.dius.pact.consumer.dsl.LambdaDsl.newJsonBody;
import static org.assertj.core.api.Assertions.assertThat;

import au.com.dius.pact.consumer.MockServer;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.V4Pact;
import au.com.dius.pact.core.model.annotations.Pact;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/** REQ-CON-001: records what a reminder needs to know about late loans. */
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "loan-service", pactVersion = PactSpecVersion.V4)
class LoanContractTest {
  private static final LocalDate TODAY = LocalDate.of(2026, 3, 16);

  @Pact(provider = "loan-service", consumer = "notice-service")
  V4Pact findsLateLoan(PactDslWithProvider pact) {
    return pact.given("member m1 has a book that was due on 2026-03-10")
        .uponReceiving("a request for late loans")
        .method("GET")
        .path("/loans")
        .query("dueBefore=2026-03-16")
        .willRespondWith()
        .status(200)
        .body(
            newJsonBody(
                    body ->
                        body.minArrayLike(
                            "loans",
                            1,
                            loan -> {
                              loan.stringType("memberId", "m1");
                              loan.stringType("bookId", "b1");
                              loan.stringMatcher("dueOn", "\\d{4}-\\d{2}-\\d{2}", "2026-03-10");
                              loan.integerType("lateFeeCents", 150);
                            }))
                .build())
        .toPact(V4Pact.class);
  }

  @Test
  @PactTestFor(pactMethod = "findsLateLoan")
  @DisplayName("REQ-CON-001: reads who is late, with which book, since when and what they owe")
  void readsLateLoan(MockServer server) {
    assertThat(new HttpLoans(server.getUrl()).dueBefore(TODAY))
        .containsExactly(new Loans.Loan("m1", "b1", LocalDate.of(2026, 3, 10), 150));
  }

  @Pact(provider = "loan-service", consumer = "notice-service")
  V4Pact findsNothingLate(PactDslWithProvider pact) {
    return pact.given("no book is late")
        .uponReceiving("a request for late loans when there are none")
        .method("GET")
        .path("/loans")
        .query("dueBefore=2026-03-16")
        .willRespondWith()
        .status(200)
        .body(newJsonBody(body -> body.array("loans", loans -> {})).build())
        .toPact(V4Pact.class);
  }

  @Test
  @PactTestFor(pactMethod = "findsNothingLate")
  @DisplayName("REQ-CON-001: understands that nothing is late")
  void readsEmptyList(MockServer server) {
    assertThat(new HttpLoans(server.getUrl()).dueBefore(TODAY)).isEmpty();
  }
}
