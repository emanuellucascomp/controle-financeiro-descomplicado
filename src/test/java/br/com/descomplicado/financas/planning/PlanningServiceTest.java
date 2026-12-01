package br.com.descomplicado.financas.planning;

import static br.com.descomplicado.financas.shared.FinancialFixtures.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import br.com.descomplicado.financas.account.*;
import br.com.descomplicado.financas.dashboard.*;
import br.com.descomplicado.financas.shared.*;
import br.com.descomplicado.financas.transaction.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;

class PlanningServiceTest {
  EntryService entries = mock(EntryService.class);
  AccountService accounts = mock(AccountService.class);
  br.com.descomplicado.financas.creditcard.CardService cards =
      mock(br.com.descomplicado.financas.creditcard.CardService.class);
  br.com.descomplicado.financas.reserve.ReserveService reserves =
      mock(br.com.descomplicado.financas.reserve.ReserveService.class);
  PlanningService service =
      new PlanningService(
          entries,
          accounts,
          new DashboardService(entries, accounts, CLOCK, cards, reserves),
          CLOCK,
          cards,
          reserves);

  EntryView row(
      long id,
      EntryKind kind,
      EntryStatus status,
      String amount,
      LocalDate due,
      LocalDate competence) {
    return new EntryView(
        id,
        kind,
        "Sintético",
        new BigDecimal(amount),
        status == EntryStatus.COMPLETED ? new BigDecimal(amount) : null,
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
        false,
        false,
        false);
  }

  @BeforeEach
  void setup() {
    when(reserves.position(any()))
        .thenAnswer(
            i ->
                new br.com.descomplicado.financas.reserve.ReservePosition(
                    i.getArgument(0),
                    new BigDecimal("1000.00"),
                    Money.ZERO,
                    new BigDecimal("1000.00")));
    when(cards.pendingCash(any(), any())).thenReturn(Money.ZERO);
    when(accounts.consolidated(any())).thenReturn(new BigDecimal("1000.00"));
  }

  @Test
  void futureOpeningIncludesOverdueAndAllInterveningMonthsWithoutRepeatingActual() {
    var dec = LocalDate.of(2026, 12, 1);
    var jan = dec.plusMonths(1);
    var feb = jan.plusMonths(1);
    when(entries.all())
        .thenReturn(
            List.of(
                row(1, EntryKind.EXPENSE, EntryStatus.PENDING, "50.00", dec.minusDays(1), dec),
                row(2, EntryKind.EXPENSE, EntryStatus.PENDING, "100.00", dec, dec),
                row(3, EntryKind.INCOME, EntryStatus.PENDING, "200.00", jan, jan),
                row(4, EntryKind.EXPENSE, EntryStatus.PENDING, "300.00", feb, dec),
                row(5, EntryKind.EXPENSE, EntryStatus.COMPLETED, "999.00", dec, dec),
                row(6, EntryKind.EXPENSE, EntryStatus.CANCELLED, "888.00", jan, jan)));
    var plan = service.plan(YearMonth.of(2027, 2), null);
    var cash = plan.cash();
    assertEquals(new BigDecimal("850.00"), cash.get(0).closing());
    assertEquals(new BigDecimal("850.00"), cash.get(1).opening());
    assertEquals(new BigDecimal("1050.00"), cash.get(2).opening());
    assertEquals(new BigDecimal("750.00"), cash.get(2).closing());
    assertEquals(plan.summary().projection(), cash.get(2).closing());
    assertTrue(plan.entries().isEmpty());
  }

  @Test
  void oneTimeScenarioPropagatesWithoutChangingTheBaseForecastOrLedger() {
    when(entries.all()).thenReturn(List.of());
    var scenario = new ScenarioForm();
    scenario.setMonth(YearMonth.of(2027, 1));
    scenario.setExtraIncome(new BigDecimal("10.15"));
    scenario.setExtraExpense(new BigDecimal("200.37"));
    var plan = service.plan(scenario.getMonth(), scenario);
    assertEquals(new BigDecimal("809.78"), plan.simulatedClosing());
    assertEquals(new BigDecimal("1000.00"), plan.cash().get(0).simulated());
    assertEquals(new BigDecimal("809.78"), plan.cash().get(1).simulated());
    assertEquals(new BigDecimal("809.78"), plan.cash().get(11).simulated());
    assertEquals(new BigDecimal("1000.00"), plan.cash().get(11).closing());
    verify(entries, never()).save(any(), any(), any());
    verify(accounts, never()).adjust(any(), any());
  }

  @Test
  void historicalPlanningUsesHistoricalBalanceAndRejectsSimulation() {
    when(entries.all()).thenReturn(List.of());
    when(accounts.consolidated(LocalDate.of(2026, 11, 30))).thenReturn(new BigDecimal("765.43"));
    var month = YearMonth.of(2026, 11);
    assertEquals(new BigDecimal("765.43"), service.plan(month, null).summary().projection());
    var f = new ScenarioForm();
    f.setMonth(month);
    assertThrows(BusinessException.class, () -> service.validateScenario(f));
  }

  @Test
  void outOfHorizonAndNegativeScenariosAreRejected() {
    assertThrows(BusinessException.class, () -> service.plan(YearMonth.of(2027, 12), null));
    var f = new ScenarioForm();
    f.setMonth(YearMonth.now(CLOCK));
    f.setExtraExpense(new BigDecimal("-0.01"));
    assertThrows(BusinessException.class, () -> service.validateScenario(f));
  }

  @Test
  void pendingInvoicesAreAppliedOnceInTheirCashMonthAndCarriedForward() {
    when(entries.all()).thenReturn(List.of());
    when(cards.pendingCash(null, LocalDate.of(2026, 12, 31))).thenReturn(new BigDecimal("40.00"));
    when(cards.pendingCash(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 31)))
        .thenReturn(new BigDecimal("60.00"));
    var plan = service.plan(YearMonth.from(TODAY), null);
    assertEquals(new BigDecimal("960.00"), plan.cash().getFirst().closing());
    assertEquals(new BigDecimal("900.00"), plan.cash().get(1).closing());
    assertEquals(new BigDecimal("900.00"), plan.cash().getLast().closing());
  }

  @Test
  void freeProjectionSubtractsCurrentReservationOnceAndKeepsItConstantAcrossTheHorizon() {
    when(entries.all())
        .thenReturn(
            List.of(
                row(
                    1L,
                    EntryKind.EXPENSE,
                    EntryStatus.PENDING,
                    "800.00",
                    LocalDate.of(2027, 1, 10),
                    LocalDate.of(2027, 1, 1))));
    when(reserves.position(TODAY))
        .thenReturn(
            new br.com.descomplicado.financas.reserve.ReservePosition(
                TODAY,
                new BigDecimal("1000.00"),
                new BigDecimal("300.00"),
                new BigDecimal("700.00")));
    var f = new ScenarioForm();
    f.setMonth(YearMonth.of(2027, 1));
    f.setExtraIncome(new BigDecimal("100.00"));
    var plan = service.plan(f.getMonth(), f);
    assertEquals(new BigDecimal("1000.00"), plan.cash().getFirst().closing());
    assertEquals(new BigDecimal("700.00"), plan.cash().getFirst().freeClosing());
    assertEquals(new BigDecimal("200.00"), plan.cash().get(1).closing());
    assertEquals(new BigDecimal("-100.00"), plan.cash().get(1).freeClosing());
    assertEquals(new BigDecimal("0.00"), plan.cash().get(1).freeSimulated());
    assertEquals(new BigDecimal("300.00"), plan.cash().getLast().reserved());
    assertEquals(new BigDecimal("-100.00"), plan.cash().getLast().freeClosing());
  }

  @Test
  void zeroIncomeDoesNotDivideAndDeficitRemainsVisible() {
    when(entries.all())
        .thenReturn(
            List.of(
                row(
                    1,
                    EntryKind.EXPENSE,
                    EntryStatus.PENDING,
                    "1100.10",
                    TODAY,
                    TODAY.withDayOfMonth(1))));
    var plan = service.plan(YearMonth.now(CLOCK), null);
    assertNull(plan.summary().commitment());
    assertEquals(new BigDecimal("-100.10"), plan.cash().getFirst().closing());
  }
}
