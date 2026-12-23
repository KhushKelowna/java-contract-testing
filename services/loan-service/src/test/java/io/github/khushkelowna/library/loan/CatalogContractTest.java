package io.github.khushkelowna.library.loan;

import static au.com.dius.pact.consumer.dsl.LambdaDsl.newJsonBody;
import static org.assertj.core.api.Assertions.assertThat;

import au.com.dius.pact.consumer.MockServer;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.V4Pact;
import au.com.dius.pact.core.model.annotations.Pact;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/** REQ-CON-001: records exactly what the loan service needs from the catalog, and nothing more. */
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "catalog-service", pactVersion = PactSpecVersion.V4)
class CatalogContractTest {
  @Pact(provider = "catalog-service", consumer = "loan-service")
  V4Pact findsBook(PactDslWithProvider pact) {
    return pact.given("book b1 has a copy on the shelf")
        .uponReceiving("a request for the loan period of a book")
        .method("GET")
        .path("/books/b1")
        .willRespondWith()
        .status(200)
        .body(newJsonBody(book -> book.integerType("loanDays", 21)).build())
        .toPact(V4Pact.class);
  }

  @Test
  @PactTestFor(pactMethod = "findsBook")
  @DisplayName("REQ-CON-001: reads the loan period of a book")
  void readsLoanPeriod(MockServer server) {
    assertThat(new HttpCatalog(server.getUrl()).find("b1")).contains(new Catalog.Book(21));
  }

  @Pact(provider = "catalog-service", consumer = "loan-service")
  V4Pact missesBook(PactDslWithProvider pact) {
    return pact.given("book b1 does not exist")
        .uponReceiving("a request for a book that does not exist")
        .method("GET")
        .path("/books/b1")
        .willRespondWith()
        .status(404)
        .toPact(V4Pact.class);
  }

  @Test
  @PactTestFor(pactMethod = "missesBook")
  @DisplayName("REQ-CON-001: understands that a book does not exist")
  void understandsMissingBook(MockServer server) {
    assertThat(new HttpCatalog(server.getUrl()).find("b1")).isEmpty();
  }

  @Pact(provider = "catalog-service", consumer = "loan-service")
  V4Pact takesCopy(PactDslWithProvider pact) {
    return pact.given("book b1 has a copy on the shelf")
        .uponReceiving("a checkout of a book with a copy on the shelf")
        .method("POST")
        .path("/books/b1/checkouts")
        .willRespondWith()
        .status(201)
        .toPact(V4Pact.class);
  }

  @Test
  @PactTestFor(pactMethod = "takesCopy")
  @DisplayName("REQ-CON-001: takes a copy off the shelf")
  void takesCopyOffShelf(MockServer server) {
    assertThat(new HttpCatalog(server.getUrl()).checkOut("b1")).isTrue();
  }

  @Pact(provider = "catalog-service", consumer = "loan-service")
  V4Pact findsNoCopies(PactDslWithProvider pact) {
    return pact.given("every copy of book b1 is on loan")
        .uponReceiving("a checkout of a book with no copies left")
        .method("POST")
        .path("/books/b1/checkouts")
        .willRespondWith()
        .status(409)
        .toPact(V4Pact.class);
  }

  @Test
  @PactTestFor(pactMethod = "findsNoCopies")
  @DisplayName("REQ-CON-001: understands that every copy is on loan")
  void understandsNoCopies(MockServer server) {
    assertThat(new HttpCatalog(server.getUrl()).checkOut("b1")).isFalse();
  }

  @Pact(provider = "catalog-service", consumer = "loan-service")
  V4Pact putsCopyBack(PactDslWithProvider pact) {
    return pact.given("book b1 has a copy on the shelf")
        .uponReceiving("a check-in of a book")
        .method("POST")
        .path("/books/b1/checkins")
        .willRespondWith()
        .status(200)
        .toPact(V4Pact.class);
  }

  @Test
  @PactTestFor(pactMethod = "putsCopyBack")
  @DisplayName("REQ-CON-001: puts a copy back on the shelf")
  void putsCopyBackOnShelf(MockServer server) {
    new HttpCatalog(server.getUrl()).checkIn("b1");
  }
}
