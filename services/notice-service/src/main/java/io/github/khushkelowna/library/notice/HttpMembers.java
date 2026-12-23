package io.github.khushkelowna.library.notice;

/** Talks to member-service. */
public final class HttpMembers implements Members {
  private final Upstream upstream;

  public HttpMembers(String baseUrl) {
    this.upstream = new Upstream("member-service", baseUrl);
  }

  @Override
  public Member get(String memberId) {
    return upstream.get("/members/" + memberId, Member.class);
  }
}
