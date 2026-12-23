package io.github.khushkelowna.library.release;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TestReportTest {
  private static final String XML =
      """
      <testsuite name="JUnit Jupiter">
        <testcase name="honoursContract()[1]">
          <failure message="Upon a request&#10;Failures:&#10;&#10;1) Verifying&#10;&#10;    1.1) body: $ Actual map is missing the following keys: name&#10;&#10;        {&#10;    1.2) status: expected status of 409 but was 422&#10;"/>
          <system-out>&#10;display-name: JUnit Jupiter > Test > honours > loan-service - a checkout</system-out>
        </testcase>
        <testcase name="starts()">
          <error message="It did not start&#10;at line 3"/>
        </testcase>
        <testcase name="works()"/>
      </testsuite>
      """;

  @Test
  @DisplayName("REQ-REL-004: names the example and lists every mismatch")
  void readsFailures() throws IOException {
    TestReport report = TestReport.parse(XML);

    assertThat(report.tests()).hasSize(3);
    assertThat(report.failures()).hasSize(2);
    assertThat(report.failures().getFirst().name()).isEqualTo("loan-service - a checkout");
    assertThat(report.failures().getFirst().details())
        .containsExactly(
            "body: $ Actual map is missing the following keys: name",
            "status: expected status of 409 but was 422");
  }

  @Test
  @DisplayName("REQ-REL-005: a test that crashed counts as failed")
  void readsErrors() throws IOException {
    TestReport.TestCase crashed = TestReport.parse(XML).failures().get(1);

    assertThat(crashed.name()).isEqualTo("starts()");
    assertThat(crashed.details()).isEqualTo(List.of("It did not start"));
  }

  @Test
  @DisplayName("REQ-REL-005: refuses a report it cannot read, or that loads other files")
  void refusesBadReports() {
    assertThatThrownBy(() -> TestReport.parse("<testsuite>")).isInstanceOf(IOException.class);
    assertThatThrownBy(() -> TestReport.parse("<!DOCTYPE a [<!ENTITY b \"c\">]><a>&b;</a>"))
        .isInstanceOf(IOException.class);
  }
}
