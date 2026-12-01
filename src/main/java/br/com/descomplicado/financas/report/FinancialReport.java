package br.com.descomplicado.financas.report;

import br.com.descomplicado.financas.account.AccountMovement;
import br.com.descomplicado.financas.transaction.EntryKind;
import java.math.BigDecimal;
import java.time.*;
import java.util.List;

public record FinancialReport(
    YearMonth fromMonth,
    YearMonth toMonth,
    YearMonth previousFrom,
    YearMonth previousTo,
    LocalDate cutoff,
    Long categoryId,
    Long accountId,
    Totals totals,
    List<Comparison> comparison,
    List<MonthRow> months,
    List<Category> categories,
    List<ConsumptionRow> consumptionRows,
    Cash cash) {
  public record Totals(
      BigDecimal incomeExpected,
      BigDecimal incomeActual,
      BigDecimal expenseExpected,
      BigDecimal directExpenseActual,
      BigDecimal cardConsumption,
      BigDecimal consumption,
      BigDecimal result,
      BigDecimal expectedResult) {}

  public record Comparison(
      String label,
      BigDecimal current,
      BigDecimal previous,
      BigDecimal difference,
      BigDecimal percentage) {}

  public record MonthRow(
      YearMonth month,
      Totals totals,
      BigDecimal bankClosing,
      BigDecimal reserved,
      BigDecimal free) {}

  public record Category(
      Long id,
      String name,
      EntryKind kind,
      BigDecimal expected,
      BigDecimal realized,
      BigDecimal cardConsumption) {}

  public enum ConsumptionOrigin {
    ENTRY("Lançamento direto"),
    CARD("Parcela de cartão");
    private final String label;

    ConsumptionOrigin(String label) {
      this.label = label;
    }

    public String getLabel() {
      return label;
    }
  }

  public record ConsumptionRow(
      ConsumptionOrigin origin,
      Long id,
      Long referenceId,
      LocalDate competence,
      EntryKind kind,
      String description,
      Long categoryId,
      String category,
      String accountOrCard,
      BigDecimal expected,
      BigDecimal directActual,
      BigDecimal cardConsumption,
      String status,
      LocalDate dueDate,
      LocalDate actualDate) {}

  public enum CashOrigin {
    OPENING("Abertura de conta"),
    MOVEMENT("Movimento bancário");
    private final String label;

    CashOrigin(String label) {
      this.label = label;
    }

    public String getLabel() {
      return label;
    }
  }

  public record CashRow(
      CashOrigin origin,
      Long id,
      LocalDate date,
      Long accountId,
      String account,
      String description,
      AccountMovement.Kind kind,
      AccountMovement.Kind effectiveKind,
      Long reversalOf,
      BigDecimal amount,
      BigDecimal runningBalance) {}

  public record Cash(
      LocalDate start,
      LocalDate cutoff,
      BigDecimal opening,
      BigDecimal openingAdditions,
      BigDecimal income,
      BigDecimal directExpenses,
      BigDecimal invoices,
      BigDecimal transfers,
      BigDecimal adjustments,
      BigDecimal net,
      BigDecimal closing,
      BigDecimal reserved,
      BigDecimal free,
      BigDecimal reconciliationDifference,
      List<CashRow> rows) {}
}
