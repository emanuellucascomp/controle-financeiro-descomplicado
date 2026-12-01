package br.com.descomplicado.financas.report;

import java.math.*;
import java.nio.charset.StandardCharsets;
import org.springframework.stereotype.Component;

@Component
public class CsvReportExporter {
  public byte[] export(FinancialReport report, String type) {
    var csv = new Csv();
    switch (type) {
      case "competencia" -> {
        csv.row(
            "Origem",
            "ID",
            "Competência",
            "Tipo",
            "Descrição",
            "Categoria",
            "Conta ou cartão",
            "Previsto (BRL)",
            "Recebido/pago diretamente (BRL)",
            "Consumo de cartão (BRL)",
            "Situação",
            "Data prevista",
            "Data efetiva");
        for (var r : report.consumptionRows())
          csv.row(
              r.origin().getLabel(),
              r.id(),
              r.competence(),
              r.kind().getLabel(),
              r.description(),
              r.category(),
              r.accountOrCard(),
              r.expected(),
              r.directActual(),
              r.cardConsumption(),
              r.status(),
              r.dueDate(),
              r.actualDate());
      }
      case "caixa" -> {
        csv.row(
            "Origem",
            "ID",
            "Data financeira",
            "Conta",
            "Descrição",
            "Tipo",
            "Natureza original",
            "Estorno do movimento",
            "Variação bancária (BRL)",
            "Saldo consolidado/filtrado após registro (BRL)");
        csv.row(
            "Posição inicial",
            "",
            report.cash().start().minusDays(1),
            "",
            "Saldo no fim do dia anterior",
            "",
            "",
            "",
            "",
            report.cash().opening());
        for (var r : report.cash().rows())
          csv.row(
              r.origin().getLabel(),
              r.id(),
              r.date(),
              r.account(),
              r.description(),
              r.kind() == null ? "Saldo inicial da conta" : r.kind().getLabel(),
              r.effectiveKind() == null ? "Abertura patrimonial" : r.effectiveKind().getLabel(),
              r.reversalOf(),
              r.amount(),
              r.runningBalance());
        csv.row(
            "Posição final",
            "",
            report.cash().cutoff(),
            "",
            "Saldo bancário realizado no corte",
            "",
            "",
            "",
            "",
            report.cash().closing());
      }
      case "mensal" -> {
        csv.row(
            "Mês",
            "Receitas previstas (BRL)",
            "Receitas recebidas na competência (BRL)",
            "Despesas previstas e contratadas (BRL)",
            "Despesas diretas realizadas (BRL)",
            "Consumo de cartão (BRL)",
            "Consumo total (BRL)",
            "Resultado com consumo contratado (BRL)",
            "Saldo bancário realizado no corte (BRL)",
            "Reservado no corte (BRL)",
            "Livre no corte (BRL)",
            "Corte financeiro",
            "Categoria da competência (ID; vazio=todas)",
            "Conta do caixa (ID; vazio=todas)");
        for (var m : report.months())
          csv.row(
              m.month(),
              m.totals().incomeExpected(),
              m.totals().incomeActual(),
              m.totals().expenseExpected(),
              m.totals().directExpenseActual(),
              m.totals().cardConsumption(),
              m.totals().consumption(),
              m.totals().result(),
              m.bankClosing(),
              m.reserved(),
              m.free(),
              m.month().atEndOfMonth().isAfter(report.cutoff())
                  ? report.cutoff()
                  : m.month().atEndOfMonth(),
              report.categoryId(),
              report.accountId());
      }
      default -> throw new IllegalArgumentException("Tipo de exportação inválido.");
    }
    return csv.bytes();
  }

  private static class Csv {
    private final StringBuilder content = new StringBuilder("\uFEFF");

    void row(Object... cells) {
      for (int i = 0; i < cells.length; i++) {
        if (i > 0) content.append(';');
        String value =
            cells[i] == null
                ? ""
                : cells[i] instanceof BigDecimal amount
                    ? amount.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',')
                    : cells[i].toString();
        if (cells[i] instanceof String) value = text(value);
        content.append('"').append(value.replace("\"", "\"\"")).append('"');
      }
      content.append("\r\n");
    }

    private String text(String value) {
      var index = 0;
      while (index < value.length()
          && (value.charAt(index) <= ' '
              || Character.isWhitespace(value.charAt(index))
              || Character.isSpaceChar(value.charAt(index))
              || value.charAt(index) == '\uFEFF')) index++;
      boolean control =
          !value.isEmpty()
              && (value.charAt(0) == '\t'
                  || value.charAt(0) == '\r'
                  || value.charAt(0) == '\n'
                  || value.charAt(0) == '\0');
      if (control || (index < value.length() && "=+-@＝＋－＠".indexOf(value.charAt(index)) >= 0))
        return "'\t" + value;
      return value;
    }

    byte[] bytes() {
      return content.toString().getBytes(StandardCharsets.UTF_8);
    }
  }
}
