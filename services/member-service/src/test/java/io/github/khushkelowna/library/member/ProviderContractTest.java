package io.github.khushkelowna.library.member;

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
@Provider("member-service")
@PactFolder("${contracts.dir}")
class ProviderContractTest {
  private final MemberStore store = new MemberStore();
  private Javalin app;

  @BeforeEach
  void start(PactVerificationContext context) {
    app = MemberApp.create(store).start(0);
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

  @State("member m1 is active")
  void activeMember() {
    store.clear();
    store.put(new Member("m1", "Ana Reyes", "ana@example.com", MemberStatus.ACTIVE, 3));
  }

  @State("member m1 is suspended")
  void suspendedMember() {
    store.clear();
    store.put(new Member("m1", "Ana Reyes", "ana@example.com", MemberStatus.SUSPENDED, 3));
  }

  @State("member m1 does not exist")
  void noMember() {
    store.clear();
  }
}
