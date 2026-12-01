package br.com.descomplicado.financas.reserve;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Parte reservada do saldo bancário, sem constituir patrimônio adicional. */
public record ReservePosition(
    LocalDate date, BigDecimal bankBalance, BigDecimal reserved, BigDecimal free) {}
