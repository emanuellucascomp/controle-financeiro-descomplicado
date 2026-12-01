package br.com.descomplicado.financas.account;

import java.math.BigDecimal;
import java.time.LocalDate;

public record TransferView(
    Long id,
    String source,
    String destination,
    BigDecimal amount,
    LocalDate date,
    String description,
    boolean reversed) {}
