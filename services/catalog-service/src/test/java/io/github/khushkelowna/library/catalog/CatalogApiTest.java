package io.github.khushkelowna.library.catalog;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;

import io.javalin.Javalin;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CatalogApiTest {
  private Javalin app;
  private RequestSpecification api;

  @BeforeEach
  void start() {
    app = CatalogApp.create(CatalogStore.withDemoBooks()).start(0);
    api = new RequestSpecBuilder().setPort(app.port()).build();
  }

  @AfterEach
  void stop() {
    app.stop();
  }

  @Test
  @DisplayName("REQ-CAT-001: returns a book by its id")
  void returnsBook() {
    given(api)
        .get("/books/b1")
        .then()
        .statusCode(200)
        .contentType(ContentType.JSON)
        .body("id", equalTo("b1"))
        .body("title", equalTo("The Hobbit"))
        .body("author", equalTo("J. R. R. Tolkien"))
        .body("shelf", equalTo("F-12"))
        .body("copiesAvailable", equalTo(3))
        .body("loanDays", equalTo(21));
  }

  @ParameterizedTest(name = "{0} {1}")
  @CsvSource({"GET, /books/b99", "POST, /books/b99/checkouts", "POST, /books/b99/checkins"})
  @DisplayName("REQ-CAT-002: answers 404 for a book that does not exist")
  void unknownBook(String method, String path) {
    given(api)
        .request(method, path)
        .then()
        .statusCode(404)
        .body("error", equalTo("BOOK_NOT_FOUND"));
  }

  @Test
  @DisplayName("REQ-CAT-003: lists every book, or only those with a copy on the shelf")
  void listsBooks() {
    given(api).get("/books").then().statusCode(200).body("books", hasSize(4));
    given(api)
        .queryParam("available", true)
        .get("/books")
        .then()
        .statusCode(200)
        .body("books.id", contains("b1", "b2", "b3"));
  }

  @Test
  @DisplayName("REQ-CAT-004: a checkout takes one copy and a check-in puts it back")
  void takesAndReturnsCopy() {
    given(api)
        .post("/books/b1/checkouts")
        .then()
        .statusCode(201)
        .body("bookId", equalTo("b1"))
        .body("copiesAvailable", equalTo(2));
    given(api)
        .post("/books/b1/checkins")
        .then()
        .statusCode(200)
        .body("copiesAvailable", equalTo(3));
  }

  @Test
  @DisplayName("REQ-CAT-005: refuses a checkout when every copy is on loan")
  void refusesWhenNoCopies() {
    given(api)
        .post("/books/b4/checkouts")
        .then()
        .statusCode(409)
        .body("error", equalTo("NO_COPIES"));
  }
}
