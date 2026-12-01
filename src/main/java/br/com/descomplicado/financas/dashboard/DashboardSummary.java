package br.com.descomplicado.financas.dashboard;

import br.com.descomplicado.financas.transaction.EntryView;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

public record DashboardSummary(
    YearMonth month,
    BigDecimal balance,
    BigDecimal incomeExpected,
    BigDecimal incomeActual,
    BigDecimal expenseExpected,
    BigDecimal expenseActual,
    BigDecimal expensePending,
    BigDecimal incomePending,
    BigDecimal result,
    BigDecimal projection,
    BigDecimal commitment,
    boolean historical,
    List<EntryView> upcoming,
    List<EntryView> overdue,
    List<CategoryTotal> categories,
    BigDecimal cardConsumption,
    BigDecimal totalConsumption,
    BigDecimal consumptionResult,
    List<br.com.descomplicado.financas.creditcard.CardService.InvoiceView> pendingInvoices,
    br.com.descomplicado.financas.reserve.ReservePosition reservePosition) {
  public record CategoryTotal(String name, BigDecimal amount) {}
}
