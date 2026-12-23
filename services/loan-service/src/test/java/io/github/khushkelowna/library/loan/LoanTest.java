package io.github.khushkelowna.library.loan;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LoanTest {
  private static final LocalDate DUE = LocalDate.of(2026, 3, 16);

  @ParameterizedTest(name = "{0} owes {1} cents")
  @CsvSource({"2026-03-01, 0", "2026-03-16, 0", "2026-03-17, 25", "2026-04-15, 750"})
  @DisplayName("REQ-LOAN-007: the late fee is 25 cents for each day after the due date")
  void lateFee(LocalDate today, int cents) {
    assertThat(new Loan("l1", "m1", "b1", DUE, Loan.Status.OPEN).lateFeeCents(today))
        .isEqualTo(cents);
  }

  @Test
  @DisplayName("REQ-LOAN-007: a returned book owes nothing more")
  void noFeeAfterReturn() {
    Loan returned = new Loan("l1", "m1", "b1", DUE, Loan.Status.OPEN).returned();
    assertThat(returned.lateFeeCents(DUE.plusDays(9))).isZero();
  }
}
