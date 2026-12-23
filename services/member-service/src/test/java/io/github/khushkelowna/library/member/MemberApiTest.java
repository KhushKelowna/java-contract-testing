package io.github.khushkelowna.library.member;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

import io.javalin.Javalin;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MemberApiTest {
  private Javalin app;
  private RequestSpecification api;

  @BeforeEach
  void start() {
    app = MemberApp.create(MemberStore.withDemoMembers()).start(0);
    api = new RequestSpecBuilder().setPort(app.port()).setContentType(ContentType.JSON).build();
  }

  @AfterEach
  void stop() {
    app.stop();
  }

  @Test
  @DisplayName("REQ-MEM-001: returns a member by their id")
  void returnsMember() {
    given(api)
        .get("/members/m1")
        .then()
        .statusCode(200)
        .contentType(ContentType.JSON)
        .body("id", equalTo("m1"))
        .body("name", equalTo("Ana Reyes"))
        .body("email", equalTo("ana@example.com"))
        .body("status", equalTo("ACTIVE"))
        .body("loanLimit", equalTo(3));
  }

  @Test
  @DisplayName("REQ-MEM-002: answers 404 for a member that does not exist")
  void unknownMember() {
    given(api)
        .get("/members/m99")
        .then()
        .statusCode(404)
        .body("error", equalTo("MEMBER_NOT_FOUND"));
  }

  @Test
  @DisplayName("REQ-MEM-003: registers an active member who can then be looked up")
  void registersMember() {
    String location =
        given(api)
            .body("{\"name\": \"Eli Novak\", \"email\": \"eli@example.com\"}")
            .post("/members")
            .then()
            .statusCode(201)
            .body("status", equalTo("ACTIVE"))
            .body("loanLimit", equalTo(3))
            .extract()
            .header("Location");
    given(api).get(location).then().statusCode(200).body("name", equalTo("Eli Novak"));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "",
        "not json",
        "null",
        "{}",
        "{\"name\": \"Eli Novak\"}",
        "{\"name\": \" \", \"email\": \"eli@example.com\"}",
        "{\"name\": \"Eli Novak\", \"email\": \"eli\"}"
      })
  @DisplayName("REQ-MEM-004: refuses a registration without a name and a valid email address")
  void refusesInvalidRegistration(String body) {
    given(api)
        .body(body)
        .post("/members")
        .then()
        .statusCode(400)
        .body("error", equalTo("INVALID_REQUEST"));
  }

  @Test
  @DisplayName("REQ-MEM-005: suspends a member")
  void suspendsMember() {
    given(api)
        .body("{\"status\": \"SUSPENDED\"}")
        .put("/members/m1/status")
        .then()
        .statusCode(200)
        .body("status", equalTo("SUSPENDED"));
    given(api).get("/members/m1").then().body("status", equalTo("SUSPENDED"));
  }

  @Test
  @DisplayName("REQ-MEM-005: refuses a status that does not exist and a member that does not exist")
  void refusesInvalidStatusChange() {
    given(api).body("{\"status\": \"ASLEEP\"}").put("/members/m1/status").then().statusCode(400);
    given(api).body("{\"status\": \"ACTIVE\"}").put("/members/m99/status").then().statusCode(404);
  }
}
