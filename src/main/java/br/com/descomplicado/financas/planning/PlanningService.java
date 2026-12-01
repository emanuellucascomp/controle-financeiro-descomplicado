package br.com.descomplicado.financas.planning;

import br.com.descomplicado.financas.account.AccountService;
import br.com.descomplicado.financas.dashboard.*;
import br.com.descomplicado.financas.shared.*;
import br.com.descomplicado.financas.transaction.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class PlanningService {
  private final EntryService entries;
  private final AccountService accounts;
  private final DashboardService dashboard;
  private final Clock clock;
  private final br.com.descomplicado.financas.reserve.ReserveService reserves;
  private final br.com.descomplicado.financas.creditcard.CardService cards;

  public PlanningService(
      EntryService entries,
      AccountService accounts,
      DashboardService dashboard,
      Clock clock,
      br.com.descomplicado.financas.creditcard.CardService cards,
      br.com.descomplicado.financas.reserve.ReserveService reserves) {
    this.entries = entries;
    this.accounts = accounts;
    this.dashboard = dashboard;
    this.clock = clock;
    this.cards = cards;
    this.reserves = reserves;
  }

  public record CashMonth(
      YearMonth month,
      BigDecimal opening,
      BigDecimal income,
      BigDecimal expense,
      BigDecimal closing,
      BigDecimal simulated,
      BigDecimal reserved,
      BigDecimal freeClosing,
      BigDecimal freeSimulated) {}

  public record Plan(
      DashboardSummary summary,
      List<EntryView> entries,
      List<CashMonth> cash,
      BigDecimal simulatedClosing,
      YearMonth horizon) {}

  public void validateMonth(YearMonth month) {
    if (month == null
        || month.getYear() < 1900
        || month.isAfter(YearMonth.now(clock).plusMonths(11)))
      throw new BusinessException("Escolha um mês desde 1900 até o fim do horizonte de 12 meses.");
  }

  public void validateScenario(ScenarioForm f) {
    validateMonth(f.getMonth());
    if (f.getMonth().isBefore(YearMonth.now(clock)))
      throw new BusinessException(
          "Simulações estão disponíveis para o mês atual e os próximos 11 meses.");
    if (f.getExtraIncome() == null
        || f.getExtraExpense() == null
        || f.getExtraIncome().signum() < 0
        || f.getExtraExpense().signum() < 0)
      throw new BusinessException("Informe valores positivos ou zero para o cenário.");
  }

  public Plan plan(YearMonth selected, ScenarioForm scenario) {
    validateMonth(selected);
    var summary = dashboard.summary(selected);
    var all = entries.all().stream().filter(e -> e.status() != EntryStatus.CANCELLED).toList();
    var monthly =
        all.stream()
            .filter(e -> YearMonth.from(e.competence()).equals(selected))
            .sorted(Comparator.comparing(EntryView::dueDate).thenComparing(EntryView::id))
            .toList();
    var today = LocalDate.now(clock);
    var now = YearMonth.from(today);
    var horizon = now.plusMonths(11);
    if (scenario != null) {
      validateScenario(scenario);
      if (!selected.equals(scenario.getMonth()))
        throw new BusinessException("O mês do cenário deve corresponder ao planejamento.");
    }
    var balance = accounts.consolidated(today);
    var simulated = balance;
    var cash = new ArrayList<CashMonth>();
    var reserved = reserves.position(today).reserved();
    for (var month = now; !month.isAfter(horizon); month = month.plusMonths(1)) {
      var opening = balance;
      var income = Money.ZERO;
      var expense = Money.ZERO;
      for (var e : all)
        if (e.status() == EntryStatus.PENDING
            && !e.dueDate().isAfter(month.atEndOfMonth())
            && (month.equals(now) || !e.dueDate().isBefore(month.atDay(1)))) {
          if (e.kind() == EntryKind.INCOME) income = income.add(e.expectedAmount());
          else expense = expense.add(e.expectedAmount());
        }
      expense =
          expense.add(
              cards.pendingCash(month.equals(now) ? null : month.atDay(1), month.atEndOfMonth()));
      balance = opening.add(income).subtract(expense);
      simulated = simulated.add(income).subtract(expense);
      if (scenario != null && month.equals(selected))
        simulated =
            simulated
                .add(Money.of(scenario.getExtraIncome()))
                .subtract(Money.of(scenario.getExtraExpense()));
      cash.add(
          new CashMonth(
              month,
              opening,
              income,
              expense,
              balance,
              simulated,
              reserved,
              balance.subtract(reserved),
              simulated.subtract(reserved)));
    }
    var simulatedClosing = summary.projection();
    if (scenario != null)
      simulatedClosing =
          simulatedClosing
              .add(Money.of(scenario.getExtraIncome()))
              .subtract(Money.of(scenario.getExtraExpense()));
    return new Plan(summary, monthly, cash, simulatedClosing, horizon);
  }
}
