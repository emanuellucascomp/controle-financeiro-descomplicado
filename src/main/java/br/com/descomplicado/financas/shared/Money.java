package br.com.descomplicado.financas.shared;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class Money {
  public static final BigDecimal ZERO = new BigDecimal("0.00");

  private Money() {}

  public static BigDecimal of(BigDecimal value) {
    if (value == null) throw new BusinessException("Informe o valor.");
    BigDecimal result = value.setScale(2, RoundingMode.HALF_UP);
    if (result.precision() > 19)
      throw new BusinessException("O valor ultrapassa o limite permitido.");
    return result;
  }

  public static BigDecimal positive(BigDecimal value) {
    BigDecimal result = of(value);
    if (result.signum() <= 0) throw new BusinessException("Informe um valor maior que zero.");
    return result;
  }
}
