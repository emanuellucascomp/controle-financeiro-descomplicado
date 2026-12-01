package br.com.descomplicado.financas.installment;

import static org.junit.jupiter.api.Assertions.*;

import br.com.descomplicado.financas.shared.BusinessException;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class InstallmentsTest {
  @Test
  void deterministicResiduePreservesTheTotal() {
    assertEquals(
        List.of(new BigDecimal("33.34"), new BigDecimal("33.33"), new BigDecimal("33.33")),
        Installments.split(new BigDecimal("100"), 3));
  }

  @Test
  void largeAmountsNeverLosePrecisionAndAllSplitsSumExactly() {
    for (int count : List.of(1, 3, 12, 120, 600)) {
      var total = new BigDecimal("99999999999999999.99");
      assertEquals(
          total,
          Installments.split(total, count).stream()
              .reduce(new BigDecimal("0.00"), BigDecimal::add));
    }
  }

  @Test
  void rejectsZeroValueInstallments() {
    assertThrows(BusinessException.class, () -> Installments.split(new BigDecimal("0.01"), 2));
    assertThrows(BusinessException.class, () -> Installments.split(new BigDecimal("1"), 0));
    assertThrows(BusinessException.class, () -> Installments.split(new BigDecimal("1"), 601));
  }

  @Test
  void originalDayIsRestoredAfterShortMonths() {
    assertEquals(LocalDate.of(2024, 2, 29), Installments.date(YearMonth.of(2024, 2), 31));
    assertEquals(LocalDate.of(2024, 3, 31), Installments.date(YearMonth.of(2024, 3), 31));
  }
}
