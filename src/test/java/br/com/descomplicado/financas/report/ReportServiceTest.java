package br.com.descomplicado.financas.report;

import static br.com.descomplicado.financas.shared.FinancialFixtures.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import br.com.descomplicado.financas.account.*;
import br.com.descomplicado.financas.category.*;
import br.com.descomplicado.financas.creditcard.*;
import br.com.descomplicado.financas.reserve.ReserveMovementRepository;
import br.com.descomplicado.financas.shared.*;
import br.com.descomplicado.financas.transaction.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.test.util.ReflectionTestUtils;

class ReportServiceTest {
  EntryService entries = mock(EntryService.class);
  ChargeRepository charges = mock(ChargeRepository.class);
  MovementRepository movements = mock(MovementRepository.class);
  AccountRepository bankRepository = mock(AccountRepository.class);
  AccountService accounts = mock(AccountService.class);
  ReserveMovementRepository allocations = mock(ReserveMovementRepository.class);
  CategoryRepository categories = mock(CategoryRepository.class);
  ReportService service =
      new ReportService(
          entries, charges, movements, bankRepository, accounts, allocations, CLOCK, categories);
  List<EntryView> entryRows = new ArrayList<>();
  List<CardCharge> cardRows = new ArrayList<>();
  List<AccountMovement> bankRows = new ArrayList<>();
  BankAccount a = account(10, "1000.00"), b = account(20, "200.00");
  long nextId = 100;

  BigDecimal money(String value) {
    return new BigDecimal(value);
  }

  ReportFilter filter(String from, String to) {
    var f = new ReportFilter();
    f.setFromMonth(YearMonth.parse(from));
    f.setToMonth(YearMonth.parse(to));
    return f;
  }

  EntryView row(
      long id, EntryKind kind, EntryStatus status, String expected, String actual, String month) {
    return new EntryView(
        id,
        kind,
        "Sintético " + id,
        money(expected),
        actual == null ? null : money(actual),
        kind == EntryKind.INCOME ? 1L : 2L,
        "Outros",
        10L,
        "Conta A",
        TODAY,
        status == EntryStatus.COMPLETED ? TODAY : null,
        YearMonth.parse(month).atDay(1),
        PaymentMethod.PIX,
        null,
        null,
        status,
        false,
        status == EntryStatus.COMPLETED,
        false);
  }

  CardCharge charge(String amount, String month, boolean cancelled) {
    var f = new CardForm();
    f.setName("Cartão sintético");
    f.setCreditLimit(money("5000.00"));
    var card = new CreditCard(f);
    ReflectionTestUtils.setField(card, "id", 1L);
    var pf = new PurchaseForm();
    pf.setDescription("Compra sintética");
    pf.setTotal(money(amount));
    pf.setPurchaseDate(YearMonth.parse(month).atDay(5));
    var c = category(EntryKind.EXPENSE);
    ReflectionTestUtils.setField(c, "name", "Outros");
    var purchase = new CardPurchase(card, pf, c, YearMonth.parse(month));
    if (cancelled) purchase.cancel("Correção sintética");
    var invoice = new CardInvoice(card, YearMonth.parse(month));
    ReflectionTestUtils.setField(invoice, "id", nextId++);
    var charge = new CardCharge(purchase, invoice, 1, money(amount));
    ReflectionTestUtils.setField(charge, "id", nextId++);
    return charge;
  }

  AccountMovement movement(
      BankAccount account, String amount, LocalDate date, AccountMovement.Kind kind) {
    FinancialEntry entry = null;
    AccountTransfer transfer = null;
    if (kind == AccountMovement.Kind.INCOME || kind == AccountMovement.Kind.EXPENSE) {
      var f = entryForm();
      f.setDueDate(date);
      f.setCompetence(YearMonth.from(date));
      var entryKind = kind == AccountMovement.Kind.INCOME ? EntryKind.INCOME : EntryKind.EXPENSE;
      entry = new FinancialEntry(entryKind, f, category(entryKind), account);
      entry.settle(money(amount).abs(), date);
    }
    if (kind == AccountMovement.Kind.TRANSFER) {
      var f = new TransferForm();
      f.setAmount(money(amount).abs());
      f.setDate(date);
      f.setDescription("Transferência");
      transfer = new AccountTransfer(a, b, f);
    }
    var m =
        new AccountMovement(
            account,
            money(amount),
            date,
            "Movimento sintético",
            kind,
            entry,
            transfer,
            UUID.randomUUID());
    ReflectionTestUtils.setField(m, "id", nextId++);
    return m;
  }

  @BeforeEach
  void setup() {
    when(categories.existsById(anyLong())).thenReturn(true);
    ReflectionTestUtils.setField(a, "openingDate", LocalDate.of(2026, 10, 1));
    ReflectionTestUtils.setField(b, "openingDate", LocalDate.of(2026, 12, 10));
    ReflectionTestUtils.setField(b, "active", false);
    when(bankRepository.findAll()).thenReturn(List.of(a, b));
    when(entries.forReport(any(), any(), any()))
        .thenAnswer(
            i -> {
              YearMonth from = i.getArgument(0), to = i.getArgument(1);
              Long category = i.getArgument(2);
              return entryRows.stream()
                  .filter(
                      e ->
                          !e.competence().isBefore(from.atDay(1))
                              && !e.competence().isAfter(to.atEndOfMonth())
                              && (category == null || category.equals(e.categoryId())))
                  .toList();
            });
    when(charges.forReport(any(), any(), any()))
        .thenAnswer(
            i -> {
              LocalDate from = i.getArgument(0), to = i.getArgument(1);
              Long category = i.getArgument(2);
              return cardRows.stream()
                  .filter(
                      c ->
                          !c.getInvoice().getMonth().isBefore(from)
                              && !c.getInvoice().getMonth().isAfter(to)
                              && (category == null
                                  || category.equals(c.getPurchase().getCategory().getId())))
                  .toList();
            });
    when(movements.forReport(any(), any(), any()))
        .thenAnswer(
            i -> {
              LocalDate from = i.getArgument(0), to = i.getArgument(1);
              Long account = i.getArgument(2);
              return bankRows.stream()
                  .filter(
                      m ->
                          !m.getFinancialDate().isBefore(from)
                              && !m.getFinancialDate().isAfter(to)
                              && (account == null || account.equals(m.getAccount().getId())))
                  .toList();
            });
    when(accounts.balance(any(), any()))
        .thenAnswer(
            i -> {
              BankAccount account = i.getArgument(0);
              LocalDate date = i.getArgument(1);
              return date.isBefore(account.getOpeningDate())
                  ? Money.ZERO
                  : account
                      .getOpeningBalance()
                      .add(
                          bankRows.stream()
                              .filter(
                                  m ->
                                      m.getAccount().getId().equals(account.getId())
                                          && !m.getFinancialDate().isAfter(date))
                              .map(AccountMovement::getAmount)
                              .reduce(Money.ZERO, BigDecimal::add));
            });
    when(allocations.total(any())).thenReturn(Money.ZERO);
    when(allocations.reservedOnAccount(anyLong(), any())).thenReturn(Money.ZERO);
  }

  @Test
  void competenceComparisonIncludesContractedCardConsumptionAndExcludesCancelledItems() {
    entryRows.addAll(
        List.of(
            row(1, EntryKind.INCOME, EntryStatus.COMPLETED, "100.00", "100.00", "2026-11"),
            row(2, EntryKind.EXPENSE, EntryStatus.COMPLETED, "50.00", "50.00", "2026-11"),
            row(3, EntryKind.INCOME, EntryStatus.COMPLETED, "200.00", "210.00", "2026-12"),
            row(4, EntryKind.INCOME, EntryStatus.PENDING, "30.00", null, "2026-12"),
            row(5, EntryKind.EXPENSE, EntryStatus.COMPLETED, "100.00", "90.00", "2026-12"),
            row(6, EntryKind.EXPENSE, EntryStatus.PENDING, "40.00", null, "2026-12"),
            row(7, EntryKind.EXPENSE, EntryStatus.CANCELLED, "999.00", null, "2026-12")));
    cardRows.addAll(
        List.of(
            charge("10.00", "2026-11", false),
            charge("33.34", "2026-12", false),
            charge("777.00", "2026-12", true)));
    var report = service.build(filter("2026-12", "2026-12"));
    assertEquals(money("230.00"), report.totals().incomeExpected());
    assertEquals(money("210.00"), report.totals().incomeActual());
    assertEquals(money("173.34"), report.totals().expenseExpected());
    assertEquals(money("123.34"), report.totals().consumption());
    assertEquals(money("86.66"), report.totals().result());
    assertEquals(money("56.66"), report.totals().expectedResult());
    assertEquals(5, report.consumptionRows().size());
    assertEquals(2, report.categories().size());
    assertEquals(
        money("123.34"),
        report.categories().stream()
            .filter(c -> c.kind() == EntryKind.EXPENSE)
            .findFirst()
            .orElseThrow()
            .realized());
    var result = report.comparison().getLast();
    assertEquals(money("40.00"), result.previous());
    assertEquals(money("46.66"), result.difference());
    assertEquals(money("116.65"), result.percentage());
  }

  @Test
  void equalLengthPreviousPeriodAndMonthsWithoutActivityRemainVisible() {
    var report = service.build(filter("2026-10", "2026-12"));
    assertEquals(YearMonth.of(2026, 7), report.previousFrom());
    assertEquals(YearMonth.of(2026, 9), report.previousTo());
    assertEquals(3, report.months().size());
    assertEquals(YearMonth.of(2026, 11), report.months().get(1).month());
    assertEquals(Money.ZERO, report.months().get(1).totals().consumption());
    assertEquals(money("1000.00"), report.months().get(1).bankClosing());
    assertEquals(TODAY, report.cutoff());
    assertTrue(report.comparison().stream().allMatch(c -> c.percentage() == null));
  }

  @Test
  void negativePreviousResultUsesAbsoluteDenominator() {
    entryRows.add(row(1, EntryKind.EXPENSE, EntryStatus.COMPLETED, "100.00", "100.00", "2026-11"));
    entryRows.add(row(2, EntryKind.EXPENSE, EntryStatus.COMPLETED, "50.00", "50.00", "2026-12"));
    var comparison = service.build(filter("2026-12", "2026-12")).comparison().getLast();
    assertEquals(money("50.00"), comparison.difference());
    assertEquals(money("50.00"), comparison.percentage());
  }

  @Test
  void cashReconcilesOpeningsTransfersAdjustmentsAndPaymentsWithoutCallingThemConsumption() {
    bankRows.add(movement(a, "210.00", TODAY.minusDays(12), AccountMovement.Kind.INCOME));
    bankRows.add(movement(a, "-90.00", TODAY.minusDays(11), AccountMovement.Kind.EXPENSE));
    var invoice = charge("100.00", "2026-11", false).getInvoice();
    var payment =
        AccountMovement.invoicePayment(
            a, invoice, money("100.00"), TODAY.minusDays(10), UUID.randomUUID());
    ReflectionTestUtils.setField(payment, "id", nextId++);
    bankRows.add(payment);
    bankRows.add(movement(a, "10.00", TODAY.minusDays(8), AccountMovement.Kind.ADJUSTMENT));
    bankRows.add(movement(a, "-50.00", TODAY.minusDays(3), AccountMovement.Kind.TRANSFER));
    bankRows.add(movement(b, "50.00", TODAY.minusDays(3), AccountMovement.Kind.TRANSFER));
    var report = service.build(filter("2026-12", "2026-12"));
    var cash = report.cash();
    assertEquals(money("1000.00"), cash.opening());
    assertEquals(money("200.00"), cash.openingAdditions());
    assertEquals(money("210.00"), cash.income());
    assertEquals(money("90.00"), cash.directExpenses());
    assertEquals(money("100.00"), cash.invoices());
    assertEquals(Money.ZERO, cash.transfers());
    assertEquals(money("10.00"), cash.adjustments());
    assertEquals(money("1230.00"), cash.closing());
    assertEquals(Money.ZERO, cash.reconciliationDifference());
    assertEquals(cash.closing(), cash.rows().getLast().runningBalance());
    assertEquals(Money.ZERO, report.totals().consumption());
  }

  @Test
  void cashAccountAndCompetenceCategoryFiltersHaveIndependentScopes() {
    entryRows.add(row(1, EntryKind.INCOME, EntryStatus.COMPLETED, "200.00", "210.00", "2026-12"));
    entryRows.add(row(2, EntryKind.EXPENSE, EntryStatus.COMPLETED, "100.00", "90.00", "2026-12"));
    cardRows.add(charge("33.34", "2026-12", false));
    bankRows.add(movement(a, "-50.00", TODAY, AccountMovement.Kind.TRANSFER));
    bankRows.add(movement(b, "50.00", TODAY, AccountMovement.Kind.TRANSFER));
    var f = filter("2026-12", "2026-12");
    f.setCategoryId(2L);
    f.setAccountId(20L);
    var report = service.build(f);
    assertEquals(Money.ZERO, report.totals().incomeActual());
    assertEquals(money("123.34"), report.totals().consumption());
    assertEquals(money("250.00"), report.cash().closing());
    assertEquals(money("50.00"), report.cash().transfers());
    assertTrue(report.cash().rows().stream().allMatch(r -> r.accountId() == 20L));
  }

  @Test
  void invoicePaymentNeverRepeatsCardConsumption() {
    var charge = charge("33.34", "2026-12", false);
    cardRows.add(charge);
    var before = service.build(filter("2026-12", "2026-12"));
    var payment =
        AccountMovement.invoicePayment(
            a, charge.getInvoice(), money("33.34"), TODAY, UUID.randomUUID());
    ReflectionTestUtils.setField(payment, "id", nextId++);
    bankRows.add(payment);
    charge.getInvoice().pay(money("33.34"), TODAY);
    var after = service.build(filter("2026-12", "2026-12"));
    assertEquals(before.totals().consumption(), after.totals().consumption());
    assertEquals(money("33.34"), after.cash().invoices());
    assertEquals(before.cash().closing().subtract(money("33.34")), after.cash().closing());
  }

  @Test
  void reversalOffsetsTheOriginalCashNatureAndKeepsBothRows() {
    var original = movement(a, "-80.00", TODAY.minusDays(2), AccountMovement.Kind.EXPENSE);
    var reversal = original.reversal(UUID.randomUUID());
    ReflectionTestUtils.setField(reversal, "id", nextId++);
    bankRows.addAll(List.of(original, reversal));
    var cash = service.build(filter("2026-12", "2026-12")).cash();
    assertEquals(Money.ZERO, cash.directExpenses());
    assertEquals(money("1200.00"), cash.closing());
    assertEquals(
        2,
        cash.rows().stream()
            .filter(r -> r.origin() == FinancialReport.CashOrigin.MOVEMENT)
            .count());
    assertEquals(
        original.getId(),
        cash.rows().stream()
            .filter(r -> r.kind() == AccountMovement.Kind.REVERSAL)
            .findFirst()
            .orElseThrow()
            .reversalOf());
  }

  @Test
  void reservedAmountsAreAlreadyInsideBankPositionsAndYieldIsIncomeOnlyOnce() {
    entryRows.add(row(1, EntryKind.INCOME, EntryStatus.COMPLETED, "20.00", "20.00", "2026-12"));
    bankRows.add(movement(a, "20.00", TODAY, AccountMovement.Kind.INCOME));
    when(allocations.total(TODAY)).thenReturn(money("20.00"));
    var report = service.build(filter("2026-12", "2026-12"));
    assertEquals(money("20.00"), report.totals().incomeActual());
    assertEquals(money("20.00"), report.cash().income());
    assertEquals(money("1220.00"), report.cash().closing());
    assertEquals(money("1200.00"), report.cash().free());
    assertEquals(money("1200.00"), report.months().getFirst().free());
  }

  @Test
  void competenceAndPaymentDateCanFallInDifferentMonths() {
    entryRows.add(row(1, EntryKind.EXPENSE, EntryStatus.COMPLETED, "100.00", "90.00", "2026-11"));
    bankRows.add(movement(a, "-90.00", TODAY, AccountMovement.Kind.EXPENSE));
    var report = service.build(filter("2026-12", "2026-12"));
    assertEquals(Money.ZERO, report.totals().consumption());
    assertEquals(money("90.00"), report.cash().directExpenses());
    assertEquals(money("90.00"), report.comparison().get(5).previous());
  }

  @Test
  void cashCutoffNeverIncludesFutureRealizedRows() {
    bankRows.add(movement(a, "500.00", TODAY.plusDays(1), AccountMovement.Kind.INCOME));
    var report = service.build(filter("2026-12", "2026-12"));
    assertEquals(TODAY, report.cutoff());
    assertEquals(Money.ZERO, report.cash().income());
    assertEquals(money("1200.00"), report.cash().closing());
  }

  @Test
  void reconciliationDifferenceIsVisibleAndNeverCreatesAnAdjustment() {
    when(accounts.balance(a, TODAY)).thenReturn(money("999.00"));
    var report = service.build(filter("2026-12", "2026-12"));
    var cash = report.cash();
    assertEquals(cash.closing(), report.months().getLast().bankClosing());
    assertEquals(money("-1.00"), cash.reconciliationDifference());
    verify(accounts, never()).adjust(any(), any());
    verify(movements, never()).save(any());
  }

  @Test
  void invalidRangesAndUnknownAccountsAreRejectedWithoutWriting() {
    assertThrows(BusinessException.class, () -> service.build(filter("2026-12", "2026-11")));
    assertThrows(BusinessException.class, () -> service.build(filter("2024-12", "2026-12")));
    assertThrows(BusinessException.class, () -> service.build(filter("2027-01", "2027-01")));
    assertThrows(BusinessException.class, () -> service.build(filter("1899-01", "1899-01")));
    var f = filter("2026-12", "2026-12");
    f.setAccountId(99L);
    assertThrows(BusinessException.class, () -> service.build(f));
    when(categories.existsById(99L)).thenReturn(false);
    f.setAccountId(null);
    f.setCategoryId(99L);
    assertThrows(BusinessException.class, () -> service.build(f));
    verify(movements, never()).save(any());
  }
}
