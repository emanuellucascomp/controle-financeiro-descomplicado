package br.com.descomplicado.financas.shared;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class MoneyTest {
  @Test
  void monetaryRoundingIsExplicitHalfUp() {
    assertEquals(new BigDecimal("1.01"), Money.of(new BigDecimal("1.005")));
    assertEquals(new BigDecimal("-1.01"), Money.of(new BigDecimal("-1.005")));
  }

  @Test
  void zeroNegativeAndOversizedPaymentsAreRejected() {
    assertThrows(BusinessException.class, () -> Money.positive(new BigDecimal("0.004")));
    assertThrows(BusinessException.class, () -> Money.positive(new BigDecimal("-1")));
    assertThrows(BusinessException.class, () -> Money.of(new BigDecimal("100000000000000000.00")));
  }
}
