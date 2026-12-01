package br.com.descomplicado.financas.report;

import static br.com.descomplicado.financas.report.FinancialReport.*;

import br.com.descomplicado.financas.account.*;
import br.com.descomplicado.financas.creditcard.*;
import br.com.descomplicado.financas.reserve.ReserveMovementRepository;
import br.com.descomplicado.financas.shared.*;
import br.com.descomplicado.financas.transaction.*;
import java.math.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class ReportService {
  private final EntryService entries;
  private final ChargeRepository charges;
  private final MovementRepository movements;
  private final AccountRepository accountRepository;
  private final AccountService accounts;
  private final ReserveMovementRepository allocations;
  private final Clock clock;
  private final br.com.descomplicado.financas.category.CategoryRepository categories;

  public ReportService(
      EntryService entries,
      ChargeRepository charges,
      MovementRepository movements,
      AccountRepository accountRepository,
      AccountService accounts,
      ReserveMovementRepository allocations,
      Clock clock,
      br.com.descomplicado.financas.category.CategoryRepository categories) {
    this.entries = entries;
    this.charges = charges;
    this.movements = movements;
    this.accountRepository = accountRepository;
    this.accounts = accounts;
    this.allocations = allocations;
    this.clock = clock;
    this.categories = categories;
  }

  public void validate(ReportFilter f) {
    var from = f.getFromMonth();
    var to = f.getToMonth();
    if (from == null
        || to == null
        || from.getYear() < 1900
        || to.isBefore(from)
        || ChronoUnit.MONTHS.between(from, to) >= 24
        || to.isAfter(YearMonth.now(clock)))
      throw new BusinessException(
          "Escolha um intervalo de 1 a 24 meses, desde 1900 até o mês atual. Para períodos futuros,"
              + " use Planejamento.");
    if ((f.getAccountId() != null && f.getAccountId() < 1)
        || (f.getCategoryId() != null && f.getCategoryId() < 1))
      throw new BusinessException("Confira os filtros de conta e categoria.");
    if (f.getCategoryId() != null && !categories.existsById(f.getCategoryId()))
      throw new BusinessException("Categoria não encontrada. Confira o filtro de competência.");
  }

  public FinancialReport build(ReportFilter f) {
    validate(f);
    var from = f.getFromMonth();
    var to = f.getToMonth();
    var count = ChronoUnit.MONTHS.between(from, to) + 1;
    var previousFrom = from.minusMonths(count);
    var previousTo = from.minusMonths(1);
    var today = LocalDate.now(clock);
    var cutoff = to.atEndOfMonth().isAfter(today) ? today : to.atEndOfMonth();
    var allRows = new ArrayList<ConsumptionRow>();
    for (var e : entries.forReport(previousFrom, to, f.getCategoryId()))
      if (e.status() != EntryStatus.CANCELLED
          && (f.getCategoryId() == null || f.getCategoryId().equals(e.categoryId())))
        allRows.add(
            new ConsumptionRow(
                ConsumptionOrigin.ENTRY,
                e.id(),
                e.id(),
                e.competence(),
                e.kind(),
                e.description(),
                e.categoryId(),
                e.category(),
                e.account(),
                e.expectedAmount(),
                e.status() == EntryStatus.COMPLETED ? e.actualAmount() : null,
                Money.ZERO,
                e.status().getLabel(),
                e.dueDate(),
                e.actualDate()));
    for (var c : charges.forReport(previousFrom.atDay(1), to.atDay(1), f.getCategoryId()))
      if (!c.getPurchase().isCancelled()
          && (f.getCategoryId() == null
              || f.getCategoryId().equals(c.getPurchase().getCategory().getId())))
        allRows.add(
            new ConsumptionRow(
                ConsumptionOrigin.CARD,
                c.getId(),
                c.getInvoice().getId(),
                c.getInvoice().getMonth(),
                EntryKind.EXPENSE,
                c.getPurchase().getDescription()
                    + " — parcela "
                    + c.getPosition()
                    + "/"
                    + c.getPurchase().getInstallments(),
                c.getPurchase().getCategory().getId(),
                c.getPurchase().getCategory().getName(),
                c.getInvoice().getCard().getName(),
                c.getAmount(),
                null,
                c.getAmount(),
                "Consumo contratado",
                c.getInvoice().getDueDate(),
                null));
    allRows.sort(
        Comparator.comparing(ConsumptionRow::competence)
            .thenComparing(ConsumptionRow::origin)
            .thenComparing(ConsumptionRow::id));
    var current = period(allRows, from, to);
    var previous = period(allRows, previousFrom, previousTo);
    var totals = totals(current);
    var prior = totals(previous);
    var bankAccounts =
        accountRepository.findAll().stream()
            .filter(a -> f.getAccountId() == null || a.getId().equals(f.getAccountId()))
            .toList();
    if (f.getAccountId() != null && bankAccounts.isEmpty())
      throw new BusinessException("Conta não encontrada. Confira o filtro de caixa.");
    var timelineStart = previousFrom.atDay(1);
    var base = sum(bankAccounts, a -> accounts.balance(a, timelineStart.minusDays(1)));
    var facts = new ArrayList<CashRow>();
    for (var a : bankAccounts)
      if (!a.getOpeningDate().isBefore(timelineStart) && !a.getOpeningDate().isAfter(cutoff))
        facts.add(
            new CashRow(
                CashOrigin.OPENING,
                a.getId(),
                a.getOpeningDate(),
                a.getId(),
                a.getName(),
                "Saldo inicial no começo do dia",
                null,
                null,
                null,
                a.getOpeningBalance(),
                null));
    for (var m : movements.forReport(timelineStart, cutoff, f.getAccountId())) {
      var effective = m.getReversalOf() == null ? m.getKind() : m.getReversalOf().getKind();
      facts.add(
          new CashRow(
              CashOrigin.MOVEMENT,
              m.getId(),
              m.getFinancialDate(),
              m.getAccount().getId(),
              m.getAccount().getName(),
              m.getDescription(),
              m.getKind(),
              effective,
              m.getReversalOf() == null ? null : m.getReversalOf().getId(),
              m.getAmount(),
              null));
    }
    facts.sort(
        Comparator.comparing(CashRow::date)
            .thenComparing(CashRow::origin)
            .thenComparing(CashRow::id));
    var cash = cash(facts, base, from.atDay(1), cutoff, bankAccounts, f.getAccountId());
    var months = new ArrayList<MonthRow>();
    for (var month = from; !month.isAfter(to); month = month.plusMonths(1)) {
      var end = month.atEndOfMonth().isAfter(today) ? today : month.atEndOfMonth();
      var closing = sum(bankAccounts, a -> accounts.balance(a, end));
      var reserved = reserved(f.getAccountId(), end);
      months.add(
          new MonthRow(
              month,
              totals(period(current, month, month)),
              closing,
              reserved,
              closing.subtract(reserved)));
    }
    var comparisons =
        List.of(
            compare("Receitas previstas", totals.incomeExpected(), prior.incomeExpected()),
            compare(
                "Receitas recebidas na competência", totals.incomeActual(), prior.incomeActual()),
            compare(
                "Despesas previstas e contratadas",
                totals.expenseExpected(),
                prior.expenseExpected()),
            compare(
                "Despesas diretas realizadas",
                totals.directExpenseActual(),
                prior.directExpenseActual()),
            compare(
                "Consumo contratado no cartão", totals.cardConsumption(), prior.cardConsumption()),
            compare("Consumo total", totals.consumption(), prior.consumption()),
            compare("Resultado com consumo contratado", totals.result(), prior.result()));
    return new FinancialReport(
        from,
        to,
        previousFrom,
        previousTo,
        cutoff,
        f.getCategoryId(),
        f.getAccountId(),
        totals,
        comparisons,
        months,
        categories(current),
        current,
        cash);
  }

  private List<ConsumptionRow> period(List<ConsumptionRow> rows, YearMonth from, YearMonth to) {
    return rows.stream()
        .filter(
            r ->
                !r.competence().isBefore(from.atDay(1))
                    && !r.competence().isAfter(to.atEndOfMonth()))
        .toList();
  }

  private Totals totals(List<ConsumptionRow> rows) {
    var income = rows.stream().filter(r -> r.kind() == EntryKind.INCOME).toList();
    var expense = rows.stream().filter(r -> r.kind() == EntryKind.EXPENSE).toList();
    var incomeExpected = sum(income, ConsumptionRow::expected);
    var incomeActual = sum(income, ConsumptionRow::directActual);
    var expenseExpected = sum(expense, ConsumptionRow::expected);
    var direct = sum(expense, ConsumptionRow::directActual);
    var card = sum(expense, ConsumptionRow::cardConsumption);
    return new Totals(
        incomeExpected,
        incomeActual,
        expenseExpected,
        direct,
        card,
        direct.add(card),
        incomeActual.subtract(direct).subtract(card),
        incomeExpected.subtract(expenseExpected));
  }

  private List<Category> categories(List<ConsumptionRow> rows) {
    record Key(EntryKind kind, Long id, String name) {}
    var groups = new LinkedHashMap<Key, List<ConsumptionRow>>();
    for (var r : rows)
      groups
          .computeIfAbsent(new Key(r.kind(), r.categoryId(), r.category()), k -> new ArrayList<>())
          .add(r);
    return groups.entrySet().stream()
        .map(
            e ->
                new Category(
                    e.getKey().id(),
                    e.getKey().name(),
                    e.getKey().kind(),
                    sum(e.getValue(), ConsumptionRow::expected),
                    sum(
                        e.getValue(),
                        r ->
                            (r.directActual() == null ? Money.ZERO : r.directActual())
                                .add(r.cardConsumption())),
                    sum(e.getValue(), ConsumptionRow::cardConsumption)))
        .sorted(
            Comparator.comparing(Category::kind)
                .thenComparing(Category::name)
                .thenComparing(Category::id))
        .toList();
  }

  private Comparison compare(String label, BigDecimal current, BigDecimal previous) {
    var diff = current.subtract(previous);
    var percentage =
        previous.signum() == 0
            ? null
            : diff.multiply(new BigDecimal("100")).divide(previous.abs(), 2, RoundingMode.HALF_UP);
    return new Comparison(label, current, previous, diff, percentage);
  }

  private BigDecimal reserved(Long accountId, LocalDate date) {
    return accountId == null
        ? allocations.total(date)
        : allocations.reservedOnAccount(accountId, date);
  }

  private Cash cash(
      List<CashRow> facts,
      BigDecimal base,
      LocalDate start,
      LocalDate cutoff,
      List<BankAccount> bankAccounts,
      Long accountId) {
    var opening =
        base.add(
            sum(facts.stream().filter(r -> r.date().isBefore(start)).toList(), CashRow::amount));
    var rows = new ArrayList<CashRow>();
    var running = opening;
    var additions = Money.ZERO;
    var income = Money.ZERO;
    var expenses = Money.ZERO;
    var invoices = Money.ZERO;
    var transfers = Money.ZERO;
    var adjustments = Money.ZERO;
    for (var r : facts)
      if (!r.date().isBefore(start) && !r.date().isAfter(cutoff)) {
        running = running.add(r.amount());
        rows.add(
            new CashRow(
                r.origin(),
                r.id(),
                r.date(),
                r.accountId(),
                r.account(),
                r.description(),
                r.kind(),
                r.effectiveKind(),
                r.reversalOf(),
                r.amount(),
                running));
        if (r.origin() == CashOrigin.OPENING) {
          additions = additions.add(r.amount());
          continue;
        }
        switch (r.effectiveKind()) {
          case INCOME -> income = income.add(r.amount());
          case EXPENSE -> expenses = expenses.subtract(r.amount());
          case INVOICE -> invoices = invoices.subtract(r.amount());
          case TRANSFER -> transfers = transfers.add(r.amount());
          case ADJUSTMENT -> adjustments = adjustments.add(r.amount());
          case REVERSAL ->
              throw new BusinessException(
                  "Histórico de caixa inconsistente: estorno sem natureza original.");
        }
      }
    var closing = sum(bankAccounts, a -> accounts.balance(a, cutoff));
    var reserved = reserved(accountId, cutoff);
    return new Cash(
        start,
        cutoff,
        opening,
        additions,
        income,
        expenses,
        invoices,
        transfers,
        adjustments,
        income.subtract(expenses).subtract(invoices).add(transfers).add(adjustments),
        closing,
        reserved,
        closing.subtract(reserved),
        closing.subtract(running),
        List.copyOf(rows));
  }

  private <T> BigDecimal sum(List<T> rows, Function<T, BigDecimal> amount) {
    return rows.stream().map(amount).filter(Objects::nonNull).reduce(Money.ZERO, BigDecimal::add);
  }
}
