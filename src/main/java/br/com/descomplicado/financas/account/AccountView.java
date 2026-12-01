package br.com.descomplicado.financas.account;

import java.math.BigDecimal;
import java.time.LocalDate;

public record AccountView(
    Long id,
    String name,
    String institution,
    AccountType type,
    BigDecimal openingBalance,
    LocalDate openingDate,
    boolean active,
    BigDecimal balance,
    boolean openingLocked,
    BigDecimal reserved) {
  public BigDecimal free() {
    return balance.subtract(reserved);
  }
}
