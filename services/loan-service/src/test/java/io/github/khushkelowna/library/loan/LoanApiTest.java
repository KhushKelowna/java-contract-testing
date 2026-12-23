package io.github.khushkelowna.library.loan;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;

import io.javalin.Javalin;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class LoanApiTest {
  private static final LocalDate TODAY = LocalDate.of(2026, 3, 16);
  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-03-16T09:00:00Z"), ZoneOffset.UTC);

  private Javalin app;
  private RequestSpecification api;

  @BeforeEach
  void start() {
    app =
        LoanApp.create(LoanStore.withDemoLoans(TODAY), new FakeCatalog(), new FakeMembers(), CLOCK)
            .start(0);
    api = new RequestSpecBuilder().setPort(app.port()).setContentType(ContentType.JSON).build();
  }

  @AfterEach
  void stop() {
    app.stop();
  }

  private ValidatableResponse borrow(String memberId, String bookId) {
    return given(api)
        .body("{\"memberId\": \"%s\", \"bookId\": \"%s\"}".formatted(memberId, bookId))
        .post("/loans")
        .then();
  }

  @Test
  @DisplayName("REQ-LOAN-001: lends a book until the catalog's loan period ends")
  void lendsBook() {
    String location =
        borrow("m1", "b1")
            .statusCode(201)
            .body("memberId", equalTo("m1"))
            .body("bookId", equalTo("b1"))
            .body("dueOn", equalTo("2026-04-06"))
            .body("status", equalTo("OPEN"))
            .body("lateFeeCents", equalTo(0))
            .extract()
            .header("Location");
    given(api).get(location).then().statusCode(200).body("dueOn", equalTo("2026-04-06"));
  }

  @ParameterizedTest(name = "{0} borrowing {1} gets {2} {3}")
  @CsvSource({
    "m99, b1, 404, MEMBER_NOT_FOUND",
    "m2, b1, 409, MEMBER_SUSPENDED",
    "m4, b1, 409, LOAN_LIMIT_REACHED",
    "m1, b99, 404, BOOK_NOT_FOUND",
    "m1, b4, 409, NO_COPIES",
    "down, b1, 502, UPSTREAM_ERROR"
  })
  @DisplayName("REQ-LOAN-002: says why a book cannot be borrowed")
  void refusesLoan(String memberId, String bookId, int status, String error) {
    borrow(memberId, bookId).statusCode(status).body("error", equalTo(error));
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "null", "{}", "{\"memberId\": \"m1\"}", "[", "{\"other\": 1}"})
  @DisplayName("REQ-LOAN-003: refuses a request without a member and a book")
  void refusesInvalidRequest(String body) {
    given(api)
        .body(body)
        .post("/loans")
        .then()
        .statusCode(400)
        .body("error", equalTo("INVALID_REQUEST"));
  }

  @Test
  @DisplayName("REQ-LOAN-003: refuses an id that could change the request to another service")
  void refusesUnsafeId() {
    borrow("m1/../m2", "b1").statusCode(400);
  }

  @Test
  @DisplayName("REQ-LOAN-004: a returned book frees the copy, and cannot be returned twice")
  void returnsBook() {
    String location = borrow("m1", "b1").statusCode(201).extract().header("Location");
    borrow("m1", "b1").statusCode(409);

    given(api)
        .post(location + "/return")
        .then()
        .statusCode(200)
        .body("status", equalTo("RETURNED"));
    given(api)
        .post(location + "/return")
        .then()
        .statusCode(409)
        .body("error", equalTo("ALREADY_RETURNED"));
    borrow("m1", "b1").statusCode(201);
  }

  @Test
  @DisplayName("REQ-LOAN-005: lists open loans due before a day, longest overdue first")
  void listsLateLoans() {
    given(api)
        .queryParam("dueBefore", "2026-03-16")
        .get("/loans")
        .then()
        .statusCode(200)
        .body("loans.id", contains("l1", "l2"))
        .body("loans.dueOn", contains("2026-03-10", "2026-03-15"))
        .body("loans.lateFeeCents", contains(150, 25));
  }

  @ParameterizedTest
  @ValueSource(strings = {"/loans", "/loans?dueBefore=", "/loans?dueBefore=16-03-2026"})
  @DisplayName("REQ-LOAN-005: needs a valid day to list loans")
  void refusesInvalidDay(String path) {
    given(api).get(path).then().statusCode(400).body("error", equalTo("INVALID_REQUEST"));
  }

  @Test
  @DisplayName("REQ-LOAN-006: answers 404 for a loan that does not exist")
  void unknownLoan() {
    given(api).get("/loans/l99").then().statusCode(404).body("error", equalTo("LOAN_NOT_FOUND"));
    given(api).post("/loans/l99/return").then().statusCode(404);
  }
}
