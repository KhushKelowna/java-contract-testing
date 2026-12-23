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

/** REQ-CON-001: a reminder needs a name to greet and an address to write to. */
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "member-service", pactVersion = PactSpecVersion.V4)
class MemberContractTest {
  @Pact(provider = "member-service", consumer = "notice-service")
  V4Pact findsAddress(PactDslWithProvider pact) {
    return pact.given("member m1 is active")
        .uponReceiving("a request for how to reach a member")
        .method("GET")
        .path("/members/m1")
        .willRespondWith()
        .status(200)
        .body(
            newJsonBody(
                    member -> {
                      member.stringType("name", "Ana Reyes");
                      member.stringMatcher("email", "[^@\\s]+@[^@\\s]+", "ana@example.com");
                    })
                .build())
        .toPact(V4Pact.class);
  }

  @Test
  @PactTestFor(pactMethod = "findsAddress")
  @DisplayName("REQ-CON-001: reads the name and email address of a member")
  void readsAddress(MockServer server) {
    assertThat(new HttpMembers(server.getUrl()).get("m1"))
        .isEqualTo(new Members.Member("Ana Reyes", "ana@example.com"));
  }
}
