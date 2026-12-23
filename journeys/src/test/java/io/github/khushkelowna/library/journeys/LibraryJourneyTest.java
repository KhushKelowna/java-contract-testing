package io.github.khushkelowna.library.journeys;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;

import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * What readers and staff do, with all four services running. The experiment uses these journeys to
 * decide whether a change really hurts someone.
 */
class LibraryJourneyTest {
  private static final String TODAY = "2026-03-16";

  private static final List<RunningService> RUNNING = new ArrayList<>();
  private static RunningService catalog;
  private static RunningService loans;
  private static RunningService notices;

  @BeforeAll
  static void startLibrary() throws IOException, InterruptedException {
    catalog = start("catalog-service", Map.of());
    RunningService members = start("member-service", Map.of());
    loans =
        start(
            "loan-service",
            Map.of(
                "CATALOG_URL", catalog.url(),
                "MEMBER_URL", members.url(),
                "LIBRARY_TODAY", TODAY));
    notices =
        start(
            "notice-service",
            Map.of(
                "CATALOG_URL", catalog.url(),
                "MEMBER_URL", members.url(),
                "LOAN_URL", loans.url()));
    for (RunningService service : RUNNING) {
      service.awaitReady();
    }
  }

  private static RunningService start(String name, Map<String, String> settings)
      throws IOException {
    RunningService service = RunningService.start(name, settings);
    RUNNING.add(service);
    return service;
  }

  @AfterAll
  static void stopLibrary() {
    RUNNING.forEach(RunningService::close);
  }

  private static ValidatableResponse borrow(String memberId, String bookId) {
    return given()
        .port(loans.port())
        .contentType(ContentType.JSON)
        .body(Map.of("memberId", memberId, "bookId", bookId))
        .post("/loans")
        .then();
  }

  @Test
  @DisplayName("REQ-JRN-001: a reader borrows a book for three weeks and brings it back")
  void borrowAndReturn() {
    String loan =
        borrow("m1", "b1").statusCode(201).body("status", equalTo("OPEN")).extract().path("id");
    given()
        .port(loans.port())
        .post("/loans/{id}/return", loan)
        .then()
        .statusCode(200)
        .body("status", equalTo("RETURNED"));
  }

  @Test
  @DisplayName("REQ-JRN-002: the last copy goes to one reader, and the next one is told why not")
  void lastCopy() {
    borrow("m1", "b2").statusCode(201);
    borrow("m3", "b2").statusCode(409).body("error", equalTo("NO_COPIES"));
  }

  @ParameterizedTest(name = "{0} gets {1} {2}")
  @CsvSource({
    "m2, 409, MEMBER_SUSPENDED",
    "m4, 409, LOAN_LIMIT_REACHED",
    "m99, 404, MEMBER_NOT_FOUND"
  })
  @DisplayName("REQ-JRN-003: a reader who may not borrow is told why")
  void refused(String memberId, int status, String error) {
    borrow(memberId, "b3").statusCode(status).body("error", equalTo(error));
  }

  @Test
  @DisplayName("REQ-JRN-004: a reader with a higher limit borrows another book")
  void borrowWithHigherLimit() {
    borrow("m3", "b3").statusCode(201);
  }

  @Test
  @DisplayName("REQ-JRN-005: exactly the readers with late books get a reminder with the right fee")
  void reminders() {
    List<Map<String, String>> reminders =
        given()
            .port(notices.port())
            .queryParam("on", TODAY)
            .get("/reminders")
            .then()
            .statusCode(200)
            .extract()
            .path("reminders");

    assertThat(reminders)
        .containsExactly(
            Map.of(
                "to", "ana@example.com",
                "subject", "Please return Cosmos",
                "body",
                    "Hi Ana Reyes, Cosmos was due on 10 March 2026. Your late fee so far is $1.50."),
            Map.of(
                "to", "dev@example.com",
                "subject", "Please return Emma",
                "body",
                    "Hi Dev Malik, Emma was due on 15 March 2026. Your late fee so far is $0.25."));
  }
}
