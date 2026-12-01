package br.com.descomplicado.financas.dashboard;

import br.com.descomplicado.financas.account.AccountService;
import br.com.descomplicado.financas.shared.Money;
import br.com.descomplicado.financas.transaction.*;
import java.math.*;
import java.time.*;
import java.util.*;
import java.util.function.Function;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(
    readOnly = true,
    isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
public class DashboardService {
  private final EntryService entries;
  private final AccountService accounts;
  private final Clock clock;
  private final br.com.descomplicado.financas.reserve.ReserveService reserves;
  private final br.com.descomplicado.financas.creditcard.CardService cards;

  public DashboardService(
      EntryService entries,
      AccountService accounts,
      Clock clock,
      br.com.descomplicado.financas.creditcard.CardService cards,
      br.com.descomplicado.financas.reserve.ReserveService reserves) {
    this.entries = entries;
    this.accounts = accounts;
    this.clock = clock;
    this.cards = cards;
    this.reserves = reserves;
  }

  public DashboardSummary summary(YearMonth month) {
    var today = LocalDate.now(clock);
    var end = month.atEndOfMonth();
    var all = entries.all().stream().filter(e -> e.status() != EntryStatus.CANCELLED).toList();
    var monthly = all.stream().filter(e -> YearMonth.from(e.competence()).equals(month)).toList();
    var income = monthly.stream().filter(e -> e.kind() == EntryKind.INCOME).toList();
    var expense = monthly.stream().filter(e -> e.kind() == EntryKind.EXPENSE).toList();
    var expectedIncome = sum(income, EntryView::expectedAmount);
    var cardCategories = cards.consumption(month);
    var cardConsumption =
        cardCategories.stream()
            .map(br.com.descomplicado.financas.creditcard.CardService.Consumption::amount)
            .reduce(Money.ZERO, BigDecimal::add);
    var expectedExpense = sum(expense, EntryView::expectedAmount).add(cardConsumption);
    var actualIncome =
        sum(
            income.stream().filter(e -> e.status() == EntryStatus.COMPLETED).toList(),
            EntryView::actualAmount);
    var actualExpense =
        sum(
            expense.stream().filter(e -> e.status() == EntryStatus.COMPLETED).toList(),
            EntryView::actualAmount);
    var pendingIncome =
        sum(
            income.stream().filter(e -> e.status() == EntryStatus.PENDING).toList(),
            EntryView::expectedAmount);
    var pendingExpense =
        sum(
            expense.stream().filter(e -> e.status() == EntryStatus.PENDING).toList(),
            EntryView::expectedAmount);
    boolean historical = end.isBefore(today);
    var balance = accounts.consolidated(today);
    var projection = historical ? accounts.consolidated(end) : balance;
    if (!historical)
      for (var e : all)
        if (e.status() == EntryStatus.PENDING && !e.dueDate().isAfter(end))
          projection =
              projection.add(
                  e.kind() == EntryKind.INCOME ? e.expectedAmount() : e.expectedAmount().negate());
    if (!historical) projection = projection.subtract(cards.pendingCash(null, end));
    var pendingInvoices =
        cards.invoices().stream()
            .filter(i -> !i.paid() && i.total().signum() > 0 && !i.dueDate().isAfter(end))
            .sorted(
                Comparator.comparing(
                    br.com.descomplicado.financas.creditcard.CardService.InvoiceView::dueDate))
            .toList();
    var upcoming =
        all.stream()
            .filter(
                e ->
                    e.kind() == EntryKind.EXPENSE
                        && e.status() == EntryStatus.PENDING
                        && !e.dueDate().isBefore(today)
                        && !e.dueDate().isAfter(end))
            .sorted(Comparator.comparing(EntryView::dueDate))
            .limit(6)
            .toList();
    var overdue =
        all.stream()
            .filter(e -> e.kind() == EntryKind.EXPENSE && e.overdue())
            .sorted(Comparator.comparing(EntryView::dueDate))
            .toList();
    var grouped = new TreeMap<String, BigDecimal>();
    for (var e : expense) grouped.merge(e.category(), e.expectedAmount(), BigDecimal::add);
    for (var c : cardCategories) grouped.merge(c.category(), c.amount(), BigDecimal::add);
    var categories =
        grouped.entrySet().stream()
            .map(e -> new DashboardSummary.CategoryTotal(e.getKey(), e.getValue()))
            .toList();
    var commitment =
        expectedIncome.signum() == 0
            ? null
            : expectedExpense
                .multiply(new BigDecimal("100"))
                .divide(expectedIncome, 2, RoundingMode.HALF_UP);
    return new DashboardSummary(
        month,
        balance,
        expectedIncome,
        actualIncome,
        expectedExpense,
        actualExpense,
        pendingExpense,
        pendingIncome,
        actualIncome.subtract(actualExpense),
        projection,
        commitment,
        historical,
        upcoming,
        overdue,
        categories,
        cardConsumption,
        actualExpense.add(cardConsumption),
        actualIncome.subtract(actualExpense).subtract(cardConsumption),
        pendingInvoices,
        reserves.position(historical ? end : today));
  }

  private BigDecimal sum(List<EntryView> list, Function<EntryView, BigDecimal> amount) {
    return list.stream().map(amount).reduce(Money.ZERO, BigDecimal::add);
  }
}
