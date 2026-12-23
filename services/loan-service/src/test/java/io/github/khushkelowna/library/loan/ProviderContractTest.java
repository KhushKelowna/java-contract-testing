package io.github.khushkelowna.library.loan;

import au.com.dius.pact.provider.junit5.HttpTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.State;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import io.javalin.Javalin;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;

/** REQ-CON-003: replays what every consumer of this service recorded against the real service. */
@Provider("loan-service")
@PactFolder("${contracts.dir}")
class ProviderContractTest {
  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-03-16T09:00:00Z"), ZoneOffset.UTC);

  private final LoanStore store = new LoanStore();
  private Javalin app;

  @BeforeEach
  void start(PactVerificationContext context) {
    app = LoanApp.create(store, new FakeCatalog(), new FakeMembers(), CLOCK).start(0);
    context.setTarget(new HttpTestTarget("localhost", app.port()));
  }

  @AfterEach
  void stop() {
    app.stop();
  }

  @TestTemplate
  @ExtendWith(PactVerificationInvocationContextProvider.class)
  void honoursContract(PactVerificationContext context) {
    context.verifyInteraction();
  }

  @State("member m1 has a book that was due on 2026-03-10")
  void lateLoan() {
    store.clear();
    store.put(new Loan("l1", "m1", "b1", LocalDate.of(2026, 3, 10), Loan.Status.OPEN));
  }

  @State("no book is late")
  void nothingLate() {
    store.clear();
  }
}
