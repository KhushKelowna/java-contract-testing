package io.github.khushkelowna.library.catalog;

import au.com.dius.pact.provider.junit5.HttpTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.State;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import io.javalin.Javalin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;

/** REQ-CON-003: replays what every consumer of this service recorded against the real service. */
@Provider("catalog-service")
@PactFolder("${contracts.dir}")
class ProviderContractTest {
  private final CatalogStore store = new CatalogStore();
  private Javalin app;

  @BeforeEach
  void start(PactVerificationContext context) {
    app = CatalogApp.create(store).start(0);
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

  @State("book b1 has a copy on the shelf")
  void copyOnShelf() {
    store.clear();
    store.put(new Book("b1", "The Hobbit", "J. R. R. Tolkien", "F-12", 3, 21));
  }

  @State("every copy of book b1 is on loan")
  void noCopies() {
    store.clear();
    store.put(new Book("b1", "The Hobbit", "J. R. R. Tolkien", "F-12", 0, 21));
  }

  @State("book b1 does not exist")
  void noBook() {
    store.clear();
  }
}
