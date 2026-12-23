package io.github.khushkelowna.library.member;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.javalin.Javalin;
import io.javalin.http.Context;
import java.util.Map;
import java.util.Optional;

/** The membership team's API: who may borrow, how much, and how to reach them. */
public final class MemberApp {
  private static final ObjectMapper JSON = new ObjectMapper();

  private final MemberStore store;

  private MemberApp(MemberStore store) {
    this.store = store;
  }

  /** The body of a registration request. */
  record Registration(String name, String email) {
    boolean isValid() {
      return name != null && !name.isBlank() && email != null && email.matches("[^@\\s]+@[^@\\s]+");
    }
  }

  /** The body of a status change request. */
  record StatusChange(MemberStatus status) {}

  public static void main(String[] args) {
    create(MemberStore.withDemoMembers()).start(Integer.parseInt(System.getenv("PORT")));
  }

  public static Javalin create(MemberStore store) {
    MemberApp app = new MemberApp(store);
    return Javalin.create(
        config -> {
          config.startup.showJavalinBanner = false;
          config.routes.get("/health", ctx -> ctx.json(Map.of("status", "UP")));
          config.routes.post("/members", app::register);
          config.routes.get("/members/{id}", app::get);
          config.routes.put("/members/{id}/status", app::changeStatus);
          config.routes.exception(
              JsonProcessingException.class,
              (e, ctx) -> error(ctx, 400, "INVALID_REQUEST", "The request body is not valid"));
        });
  }

  private void get(Context ctx) {
    Optional<Member> member = store.find(ctx.pathParam("id"));
    if (member.isEmpty()) {
      memberNotFound(ctx);
      return;
    }
    ctx.json(member.get());
  }

  private void register(Context ctx) throws JsonProcessingException {
    Registration registration = JSON.readValue(ctx.body(), Registration.class);
    if (registration == null || !registration.isValid()) {
      error(ctx, 400, "INVALID_REQUEST", "A name and an email address are required");
      return;
    }
    Member member = store.register(registration.name(), registration.email());
    ctx.status(201).header("Location", "/members/" + member.id()).json(member);
  }

  private void changeStatus(Context ctx) throws JsonProcessingException {
    StatusChange change = JSON.readValue(ctx.body(), StatusChange.class);
    if (change == null || change.status() == null) {
      error(ctx, 400, "INVALID_REQUEST", "A status is required");
      return;
    }
    Optional<Member> member = store.changeStatus(ctx.pathParam("id"), change.status());
    if (member.isEmpty()) {
      memberNotFound(ctx);
      return;
    }
    ctx.json(member.get());
  }

  private static void memberNotFound(Context ctx) {
    error(ctx, 404, "MEMBER_NOT_FOUND", "There is no member with this id");
  }

  private static void error(Context ctx, int status, String code, String message) {
    ctx.status(status).json(Map.of("error", code, "message", message));
  }
}
