package br.com.descomplicado.financas.transaction;

import java.math.BigDecimal;
import java.time.LocalDate;

public record EntryView(
    Long id,
    EntryKind kind,
    String description,
    BigDecimal expectedAmount,
    BigDecimal actualAmount,
    Long categoryId,
    String category,
    Long accountId,
    String account,
    LocalDate dueDate,
    LocalDate actualDate,
    LocalDate competence,
    PaymentMethod paymentMethod,
    String responsible,
    String notes,
    EntryStatus status,
    boolean overdue,
    boolean hasHistory,
    boolean linkedForecast) {}
