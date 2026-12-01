package br.com.descomplicado.financas.installment;

import br.com.descomplicado.financas.shared.*;
import java.math.*;
import java.time.*;
import java.util.*;

/** Centavos restantes vão para as primeiras parcelas, em ordem estável. */
public final class Installments {
  private Installments() {}

  public static List<BigDecimal> split(BigDecimal total, int count) {
    var amount = Money.positive(total);
    if (count < 1 || count > 600) throw new BusinessException("Informe entre 1 e 600 parcelas.");
    var cents = amount.movePointRight(2).toBigIntegerExact();
    var parts = cents.divideAndRemainder(BigInteger.valueOf(count));
    if (parts[0].signum() == 0)
      throw new BusinessException("Cada parcela deve ter ao menos um centavo.");
    var result = new ArrayList<BigDecimal>();
    for (int i = 0; i < count; i++)
      result.add(
          new BigDecimal(
              parts[0].add(i < parts[1].intValueExact() ? BigInteger.ONE : BigInteger.ZERO), 2));
    return List.copyOf(result);
  }

  public static LocalDate date(YearMonth month, int day) {
    return month.atDay(Math.min(day, month.lengthOfMonth()));
  }
}
