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

/** REQ-CON-001: records exactly what the loan service needs to know about a member. */
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "member-service", pactVersion = PactSpecVersion.V4)
class MemberContractTest {
  @Pact(provider = "member-service", consumer = "loan-service")
  V4Pact activeMember(PactDslWithProvider pact) {
    return pact.given("member m1 is active")
        .uponReceiving("a check of whether an active member may borrow")
        .method("GET")
        .path("/members/m1")
        .willRespondWith()
        .status(200)
        .body(
            newJsonBody(
                    member -> {
                      member.stringValue("status", "ACTIVE");
                      member.integerType("loanLimit", 3);
                    })
                .build())
        .toPact(V4Pact.class);
  }

  @Test
  @PactTestFor(pactMethod = "activeMember")
  @DisplayName("REQ-CON-001: reads the status and loan limit of an active member")
  void readsActiveMember(MockServer server) {
    assertThat(new HttpMembers(server.getUrl()).find("m1"))
        .contains(new Members.Member(Members.Status.ACTIVE, 3));
  }

  @Pact(provider = "member-service", consumer = "loan-service")
  V4Pact suspendedMember(PactDslWithProvider pact) {
    return pact.given("member m1 is suspended")
        .uponReceiving("a check of whether a suspended member may borrow")
        .method("GET")
        .path("/members/m1")
        .willRespondWith()
        .status(200)
        .body(
            newJsonBody(
                    member -> {
                      member.stringValue("status", "SUSPENDED");
                      member.integerType("loanLimit", 3);
                    })
                .build())
        .toPact(V4Pact.class);
  }

  @Test
  @PactTestFor(pactMethod = "suspendedMember")
  @DisplayName("REQ-CON-001: reads the status of a suspended member")
  void readsSuspendedMember(MockServer server) {
    assertThat(new HttpMembers(server.getUrl()).find("m1"))
        .contains(new Members.Member(Members.Status.SUSPENDED, 3));
  }

  @Pact(provider = "member-service", consumer = "loan-service")
  V4Pact unknownMember(PactDslWithProvider pact) {
    return pact.given("member m1 does not exist")
        .uponReceiving("a check of a member that does not exist")
        .method("GET")
        .path("/members/m1")
        .willRespondWith()
        .status(404)
        .toPact(V4Pact.class);
  }

  @Test
  @PactTestFor(pactMethod = "unknownMember")
  @DisplayName("REQ-CON-001: understands that a member does not exist")
  void understandsUnknownMember(MockServer server) {
    assertThat(new HttpMembers(server.getUrl()).find("m1")).isEmpty();
  }
}
