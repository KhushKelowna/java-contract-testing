package io.github.khushkelowna.library.notice;

/** What the notice service needs from the membership team. */
public interface Members {
  /** The only parts of a member this service reads. */
  record Member(String name, String email) {}

  Member get(String memberId);
}
