package br.com.descomplicado.financas.report;

import static br.com.descomplicado.financas.report.FinancialReport.*;
import static br.com.descomplicado.financas.shared.FinancialFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

import br.com.descomplicado.financas.account.AccountMovement;
import br.com.descomplicado.financas.shared.Money;
import br.com.descomplicado.financas.transaction.EntryKind;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CsvReportExporterTest {
  CsvReportExporter exporter = new CsvReportExporter();

  FinancialReport report(String description) {
    var amount = new BigDecimal("12.34");
    var negative = amount.negate();
    var totals =
        new Totals(Money.ZERO, Money.ZERO, amount, amount, Money.ZERO, amount, negative, negative);
    var row =
        new ConsumptionRow(
            ConsumptionOrigin.ENTRY,
            1L,
            1L,
            TODAY.withDayOfMonth(1),
            EntryKind.EXPENSE,
            description,
            2L,
            "Alimentação",
            "Conta sintética",
            amount,
            amount,
            Money.ZERO,
            "Realizada",
            TODAY,
            TODAY);
    var cashRow =
        new CashRow(
            CashOrigin.MOVEMENT,
            1L,
            TODAY,
            10L,
            "Conta sintética",
            description,
            AccountMovement.Kind.EXPENSE,
            AccountMovement.Kind.EXPENSE,
            null,
            negative,
            negative);
    var cash =
        new Cash(
            TODAY.withDayOfMonth(1),
            TODAY,
            Money.ZERO,
            Money.ZERO,
            Money.ZERO,
            amount,
            Money.ZERO,
            Money.ZERO,
            Money.ZERO,
            negative,
            negative,
            Money.ZERO,
            negative,
            Money.ZERO,
            List.of(cashRow));
    return new FinancialReport(
        YearMonth.from(TODAY),
        YearMonth.from(TODAY),
        YearMonth.from(TODAY).minusMonths(1),
        YearMonth.from(TODAY).minusMonths(1),
        TODAY,
        null,
        null,
        totals,
        List.of(),
        List.of(new MonthRow(YearMonth.from(TODAY), totals, negative, Money.ZERO, negative)),
        List.of(),
        List.of(row),
        cash);
  }

  @Test
  void usesUtf8BomSemicolonDecimalCommaAndCrLf() {
    var bytes = exporter.export(report("Descrição"), "competencia");
    assertEquals(0xEF, bytes[0] & 0xFF);
    assertEquals(0xBB, bytes[1] & 0xFF);
    assertEquals(0xBF, bytes[2] & 0xFF);
    var csv = new String(bytes, StandardCharsets.UTF_8);
    assertTrue(csv.contains("Descrição"));
    assertTrue(csv.contains("\"12,34\";\"12,34\";\"0,00\""));
    assertTrue(csv.endsWith("\r\n"));
  }

  @Test
  void quotesAndSeparatorsCannotEscapeTheCellAndEmbeddedLinesArePreserved() {
    var csv =
        new String(
            exporter.export(report("Texto; \"citado\"\r\nsegunda linha"), "competencia"),
            StandardCharsets.UTF_8);
    assertTrue(csv.contains("\"Texto; \"\"citado\"\"\r\nsegunda linha\""));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "=1+2",
        "+1+2",
        "-cmd",
        "@SUM(A1:A2)",
        "  =1+2",
        "\t=1+2",
        "\r=1+2",
        "\n=1+2",
        "＝1+2",
        "＋1+2",
        "－cmd",
        "＠SUM(A1)",
        "\uFEFF=1+2"
      })
  void formulaLikeTextIsNeutralizedInEveryDetailExport(String value) {
    for (var type : List.of("competencia", "caixa")) {
      var csv = new String(exporter.export(report(value), type), StandardCharsets.UTF_8);
      assertTrue(csv.contains("\"'\t" + value + "\""), type);
    }
  }

  @Test
  void trustedNegativeMoneyRemainsNumericAndCashHasInitialAndFinalPositions() {
    var csv = new String(exporter.export(report("Despesa"), "caixa"), StandardCharsets.UTF_8);
    assertTrue(csv.contains("\"-12,34\""));
    assertFalse(csv.contains("'\t-12,34"));
    assertTrue(csv.contains("Posição inicial"));
    assertTrue(csv.contains("Posição final"));
  }

  @Test
  void monthlyExportIncludesSeparateBankReservedAndFreeAmounts() {
    var csv = new String(exporter.export(report("Despesa"), "mensal"), StandardCharsets.UTF_8);
    assertTrue(csv.contains("Reservado no corte (BRL)"));
    assertTrue(csv.contains("Livre no corte (BRL)"));
    assertTrue(csv.contains("\"-12,34\";\"0,00\";\"-12,34\";\"2026-12-15\""));
  }

  @Test
  void unknownExportIsRejected() {
    assertThrows(
        IllegalArgumentException.class, () -> exporter.export(report("Despesa"), "invalido"));
  }
}
