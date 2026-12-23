package io.github.khushkelowna.library.loan;

import java.net.http.HttpResponse;
import java.util.Optional;

/** Talks to member-service. */
public final class HttpMembers implements Members {
  private final Upstream upstream;

  public HttpMembers(String baseUrl) {
    this.upstream = new Upstream("member-service", baseUrl);
  }

  @Override
  public Optional<Member> find(String memberId) {
    HttpResponse<String> response = upstream.get("/members/" + memberId);
    return switch (response.statusCode()) {
      case 200 -> Optional.of(upstream.read(response, Member.class));
      case 404 -> Optional.empty();
      default -> throw upstream.unexpected(response);
    };
  }
}
