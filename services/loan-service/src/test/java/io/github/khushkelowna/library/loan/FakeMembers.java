package io.github.khushkelowna.library.loan;

import java.util.Map;
import java.util.Optional;

/** The membership team's service as this team believes it behaves. */
final class FakeMembers implements Members {
  private static final Map<String, Member> MEMBERS =
      Map.of(
          "m1", new Member(Status.ACTIVE, 3),
          "m2", new Member(Status.SUSPENDED, 3),
          "m4", new Member(Status.ACTIVE, 1));

  @Override
  public Optional<Member> find(String memberId) {
    if (memberId.equals("down")) {
      throw new UpstreamException("member-service could not be reached");
    }
    return Optional.ofNullable(MEMBERS.get(memberId));
  }
}
