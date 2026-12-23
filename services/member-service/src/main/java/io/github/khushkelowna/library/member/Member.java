package io.github.khushkelowna.library.member;

/** A library member as the member API returns them. */
public record Member(String id, String name, String email, MemberStatus status, int loanLimit) {

  Member withStatus(MemberStatus newStatus) {
    return new Member(id, name, email, newStatus, loanLimit);
  }
}
