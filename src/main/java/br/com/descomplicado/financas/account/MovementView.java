package br.com.descomplicado.financas.account;

import java.math.BigDecimal;
import java.time.LocalDate;

public record MovementView(
    Long id,
    LocalDate date,
    String description,
    AccountMovement.Kind kind,
    BigDecimal amount,
    BigDecimal balance,
    boolean reversible) {}
