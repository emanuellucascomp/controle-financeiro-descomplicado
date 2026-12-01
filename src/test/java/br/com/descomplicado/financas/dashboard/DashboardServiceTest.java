package br.com.descomplicado.financas.dashboard;

import static br.com.descomplicado.financas.shared.FinancialFixtures.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import br.com.descomplicado.financas.account.*;
import br.com.descomplicado.financas.transaction.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;

class DashboardServiceTest {
  EntryService entries = mock(EntryService.class);
  AccountService accounts = mock(AccountService.class);
  br.com.descomplicado.financas.creditcard.CardService cards =
      mock(br.com.descomplicado.financas.creditcard.CardService.class);
  br.com.descomplicado.financas.reserve.ReserveService reserves =
      mock(br.com.descomplicado.financas.reserve.ReserveService.class);
  DashboardService service = new DashboardService(entries, accounts, CLOCK, cards, reserves);

  @BeforeEach
  void cardDefaults() {
    when(cards.pendingCash(any(), any()))
        .thenReturn(br.com.descomplicado.financas.shared.Money.ZERO);
  }

  EntryView row(
      long id,
      EntryKind kind,
      EntryStatus status,
      String expected,
      String actual,
      LocalDate due,
      LocalDate competence) {
    return new EntryView(
        id,
        kind,
        "Sintético",
        new BigDecimal(expected),
        actual == null ? null : new BigDecimal(actual),
        1L,
        "Categoria",
        10L,
        "Conta",
        due,
        status == EntryStatus.COMPLETED ? TODAY : null,
        competence,
        PaymentMethod.PIX,
        null,
        null,
        status,
        status == EntryStatus.PENDING && due.isBefore(TODAY),
        false,
        false);
  }

  @Test
  void projectionAddsOnlyPendingIncludingOverdueAndNeverRepeatsRealizedMoney() {
    when(accounts.consolidated(TODAY)).thenReturn(new BigDecimal("1000.00"));
    when(entries.all())
        .thenReturn(
            List.of(
                row(
                    1,
                    EntryKind.INCOME,
                    EntryStatus.COMPLETED,
                    "500.00",
                    "450.00",
                    TODAY,
                    TODAY.withDayOfMonth(1)),
                row(
                    2,
                    EntryKind.EXPENSE,
                    EntryStatus.COMPLETED,
                    "100.00",
                    "90.00",
                    TODAY,
                    TODAY.withDayOfMonth(1)),
                row(
                    3,
                    EntryKind.INCOME,
                    EntryStatus.PENDING,
                    "200.00",
                    null,
                    TODAY.plusDays(1),
                    TODAY.withDayOfMonth(1)),
                row(
                    4,
                    EntryKind.EXPENSE,
                    EntryStatus.PENDING,
                    "300.00",
                    null,
                    TODAY.plusDays(2),
                    TODAY.withDayOfMonth(1)),
                row(
                    5,
                    EntryKind.EXPENSE,
                    EntryStatus.PENDING,
                    "50.00",
                    null,
                    TODAY.minusMonths(1),
                    TODAY.minusMonths(1).withDayOfMonth(1)),
                row(
                    6,
                    EntryKind.EXPENSE,
                    EntryStatus.CANCELLED,
                    "999.00",
                    null,
                    TODAY,
                    TODAY.withDayOfMonth(1)),
                row(
                    7,
                    EntryKind.EXPENSE,
                    EntryStatus.PENDING,
                    "70.00",
                    null,
                    TODAY.plusMonths(1),
                    TODAY.plusMonths(1).withDayOfMonth(1))));
    var summary = service.summary(YearMonth.of(2026, 12));
    assertEquals(new BigDecimal("850.00"), summary.projection());
    assertEquals(new BigDecimal("700.00"), summary.incomeExpected());
    assertEquals(new BigDecimal("400.00"), summary.expenseExpected());
    assertEquals(new BigDecimal("360.00"), summary.result());
    assertEquals(new BigDecimal("300.00"), summary.expensePending());
    assertEquals(1, summary.overdue().size());
    assertEquals(new BigDecimal("57.14"), summary.commitment());
    assertEquals(new BigDecimal("780.00"), service.summary(YearMonth.of(2027, 1)).projection());
  }

  @Test
  void historicalMonthUsesHistoricalBalanceAndDoesNotApplyTodayPending() {
    when(accounts.consolidated(TODAY)).thenReturn(new BigDecimal("1000.00"));
    when(accounts.consolidated(LocalDate.of(2026, 11, 30))).thenReturn(new BigDecimal("777.00"));
    when(entries.all())
        .thenReturn(
            List.of(
                row(
                    1,
                    EntryKind.EXPENSE,
                    EntryStatus.PENDING,
                    "500.00",
                    null,
                    TODAY.minusMonths(1),
                    TODAY.minusMonths(1).withDayOfMonth(1))));
    var summary = service.summary(YearMonth.of(2026, 11));
    assertTrue(summary.historical());
    assertEquals(new BigDecimal("777.00"), summary.projection());
    assertNull(summary.commitment());
  }

  @Test
  void invoicePaymentChangesCashWithoutRepeatingConsumptionOrChangingProjection() {
    var month = YearMonth.from(TODAY);
    when(entries.all()).thenReturn(List.of());
    when(cards.consumption(month))
        .thenReturn(
            List.of(
                new br.com.descomplicado.financas.creditcard.CardService.Consumption(
                    "Alimentação", new BigDecimal("100.00"))));
    when(accounts.consolidated(TODAY)).thenReturn(new BigDecimal("1000.00"));
    when(cards.pendingCash(null, month.atEndOfMonth())).thenReturn(new BigDecimal("100.00"));
    var before = service.summary(month);
    assertEquals(new BigDecimal("100.00"), before.cardConsumption());
    assertEquals(new BigDecimal("100.00"), before.expenseExpected());
    assertEquals(new BigDecimal("100.00"), before.totalConsumption());
    assertEquals(new BigDecimal("900.00"), before.projection());
    when(accounts.consolidated(TODAY)).thenReturn(new BigDecimal("900.00"));
    when(cards.pendingCash(null, month.atEndOfMonth()))
        .thenReturn(br.com.descomplicado.financas.shared.Money.ZERO);
    var after = service.summary(month);
    assertEquals(before.projection(), after.projection());
    assertEquals(before.totalConsumption(), after.totalConsumption());
    assertEquals(new BigDecimal("-100.00"), after.consumptionResult());
  }

  @Test
  void reservedMoneyRemainsInsideBankBalanceAndHistoricalAllocationUsesTheHistoricalDate() {
    when(accounts.consolidated(TODAY)).thenReturn(new BigDecimal("1000.00"));
    when(entries.all()).thenReturn(List.of());
    var position =
        new br.com.descomplicado.financas.reserve.ReservePosition(
            TODAY, new BigDecimal("1000.00"), new BigDecimal("300.00"), new BigDecimal("700.00"));
    when(reserves.position(TODAY)).thenReturn(position);
    var summary = service.summary(YearMonth.from(TODAY));
    assertEquals(new BigDecimal("1000.00"), summary.projection());
    assertEquals(new BigDecimal("700.00"), summary.reservePosition().free());
    assertEquals(new BigDecimal("300.00"), summary.reservePosition().reserved());
    var historical = LocalDate.of(2026, 11, 30);
    when(accounts.consolidated(historical)).thenReturn(new BigDecimal("800.00"));
    when(reserves.position(historical))
        .thenReturn(
            new br.com.descomplicado.financas.reserve.ReservePosition(
                historical,
                new BigDecimal("800.00"),
                new BigDecimal("100.00"),
                new BigDecimal("700.00")));
    summary = service.summary(YearMonth.of(2026, 11));
    assertEquals(historical, summary.reservePosition().date());
    assertEquals(new BigDecimal("100.00"), summary.reservePosition().reserved());
    assertEquals(new BigDecimal("800.00"), summary.projection());
  }

  @Test
  void deficitIsNegativeAndZeroIncomeDoesNotDivideByZero() {
    when(accounts.consolidated(TODAY)).thenReturn(new BigDecimal("10.00"));
    when(entries.all())
        .thenReturn(
            List.of(
                row(
                    1,
                    EntryKind.EXPENSE,
                    EntryStatus.PENDING,
                    "100.00",
                    null,
                    TODAY,
                    TODAY.withDayOfMonth(1))));
    var summary = service.summary(YearMonth.of(2026, 12));
    assertEquals(new BigDecimal("-90.00"), summary.projection());
    assertNull(summary.commitment());
  }
}
