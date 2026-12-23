package io.github.khushkelowna.library.notice;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;

import io.javalin.Javalin;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.specification.RequestSpecification;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class NoticeApiTest {
  private static final LocalDate DUE = LocalDate.of(2026, 3, 10);

  private static final Map<String, Members.Member> MEMBERS =
      Map.of(
          "m1", new Members.Member("Ana Reyes", "ana@example.com"),
          "m4", new Members.Member("Dev Malik", "dev@example.com"));
  private static final Map<String, Books.Book> BOOKS =
      Map.of("b1", new Books.Book("The Hobbit"), "b2", new Books.Book("Dune"));

  private Javalin app;
  private RequestSpecification api;

  @BeforeEach
  void start() {
    app = NoticeApp.create(NoticeApiTest::lateLoans, MEMBERS::get, BOOKS::get).start(0);
    api = new RequestSpecBuilder().setPort(app.port()).build();
  }

  @AfterEach
  void stop() {
    app.stop();
  }

  private static List<Loans.Loan> lateLoans(LocalDate day) {
    if (day.getYear() == 2030) {
      throw new UpstreamException("loan-service could not be reached");
    }
    return List.of(
            new Loans.Loan("m1", "b1", DUE, 150), new Loans.Loan("m4", "b2", DUE.plusDays(5), 25))
        .stream()
        .filter(loan -> loan.dueOn().isBefore(day))
        .toList();
  }

  @Test
  @DisplayName("REQ-NOTE-001: writes one reminder for each late loan")
  void writesReminders() {
    given(api)
        .queryParam("on", "2026-03-16")
        .get("/reminders")
        .then()
        .statusCode(200)
        .body("reminders.to", contains("ana@example.com", "dev@example.com"))
        .body("reminders[0].subject", equalTo("Please return The Hobbit"))
        .body(
            "reminders[0].body",
            equalTo(
                "Hi Ana Reyes, The Hobbit was due on 10 March 2026. "
                    + "Your late fee so far is $1.50."));
  }

  @Test
  @DisplayName("REQ-NOTE-002: writes nothing when no book is late")
  void writesNothing() {
    given(api)
        .queryParam("on", "2026-03-10")
        .get("/reminders")
        .then()
        .statusCode(200)
        .body("reminders", empty());
  }

  @ParameterizedTest
  @ValueSource(strings = {"/reminders", "/reminders?on=", "/reminders?on=tomorrow"})
  @DisplayName("REQ-NOTE-003: needs a valid day")
  void refusesInvalidDay(String path) {
    given(api).get(path).then().statusCode(400).body("error", equalTo("INVALID_REQUEST"));
  }

  @Test
  @DisplayName("REQ-NOTE-004: says so when another service cannot be used")
  void reportsUpstreamFailure() {
    given(api)
        .queryParam("on", "2030-01-01")
        .get("/reminders")
        .then()
        .statusCode(502)
        .body("error", equalTo("UPSTREAM_ERROR"));
  }

  @ParameterizedTest(name = "{0} cents is {1}")
  @CsvSource({"0, $0.00", "5, $0.05", "150, $1.50", "10000, $100.00"})
  @DisplayName("REQ-NOTE-005: shows a fee in dollars and cents")
  void formatsFee(int cents, String expected) {
    org.assertj.core.api.Assertions.assertThat(Reminder.dollars(cents)).isEqualTo(expected);
  }
}
