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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/** REQ-CON-001: a reminder only needs the title of the book. */
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "catalog-service", pactVersion = PactSpecVersion.V4)
class CatalogContractTest {
  @Pact(provider = "catalog-service", consumer = "notice-service")
  V4Pact findsTitle(PactDslWithProvider pact) {
    return pact.given("book b1 has a copy on the shelf")
        .uponReceiving("a request for the title of a book")
        .method("GET")
        .path("/books/b1")
        .willRespondWith()
        .status(200)
        .body(newJsonBody(book -> book.stringType("title", "The Hobbit")).build())
        .toPact(V4Pact.class);
  }

  @Test
  @PactTestFor(pactMethod = "findsTitle")
  @DisplayName("REQ-CON-001: reads the title of a book")
  void readsTitle(MockServer server) {
    assertThat(new HttpBooks(server.getUrl()).get("b1")).isEqualTo(new Books.Book("The Hobbit"));
  }
}
