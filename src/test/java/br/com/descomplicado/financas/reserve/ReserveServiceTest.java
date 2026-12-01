package br.com.descomplicado.financas.reserve;

import static br.com.descomplicado.financas.shared.FinancialFixtures.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import br.com.descomplicado.financas.account.*;
import br.com.descomplicado.financas.shared.*;
import br.com.descomplicado.financas.transaction.EntryKind;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

class ReserveServiceTest {
  ReserveRepository reserves = mock(ReserveRepository.class);
  ReserveMovementRepository ledger = mock(ReserveMovementRepository.class);
  AccountService accounts = mock(AccountService.class);
  MovementRepository movements = mock(MovementRepository.class);
  OperationGuard operations = mock(OperationGuard.class);
  ReserveService service =
      new ReserveService(reserves, ledger, accounts, movements, operations, CLOCK);
  BankAccount account = account(10, "1000.00");
  ReserveGoal goal;

  ReserveForm form() {
    var f = new ReserveForm();
    f.setName("Reserva sintética");
    f.setAccountId(10L);
    f.setTargetAmount(new BigDecimal("300.00"));
    return f;
  }

  AllocationForm allocation(String amount) {
    var f = new AllocationForm();
    f.setAmount(new BigDecimal(amount));
    f.setDescription("Destinação sintética");
    return f;
  }

  ReserveReversalForm correction() {
    var f = new ReserveReversalForm();
    f.setDescription("Correção sintética");
    return f;
  }

  ReserveMovement record(long id, String amount, ReserveMovement.Kind kind, LocalDate date) {
    var m =
        new ReserveMovement(
            goal,
            new BigDecimal(amount),
            kind,
            date,
            "Histórico sintético",
            null,
            UUID.randomUUID());
    ReflectionTestUtils.setField(m, "id", id);
    return m;
  }

  @BeforeEach
  void setup() {
    goal = new ReserveGoal(form(), account);
    ReflectionTestUtils.setField(goal, "id", 1L);
    ReflectionTestUtils.setField(goal, "version", 0L);
    when(reserves.lock(1L)).thenReturn(Optional.of(goal));
    when(reserves.findById(1L)).thenReturn(Optional.of(goal));
    when(accounts.lock(10L)).thenReturn(account);
    when(accounts.balance(account, TODAY)).thenReturn(new BigDecimal("1000.00"));
    when(ledger.reservedOnAccount(10L, TODAY)).thenReturn(new BigDecimal("200.00"));
    when(ledger.balance(1L, TODAY)).thenReturn(new BigDecimal("200.00"));
    when(operations.claim(any(), any())).thenReturn(true);
  }

  @Test
  void positionAllocatesExistingAssetsWithoutSummingThemAgain() {
    when(accounts.consolidated(TODAY)).thenReturn(new BigDecimal("1000.00"));
    when(ledger.total(TODAY)).thenReturn(new BigDecimal("300.00"));
    var p = service.position(TODAY);
    assertEquals(new BigDecimal("1000.00"), p.bankBalance());
    assertEquals(new BigDecimal("700.00"), p.free());
  }

  @Test
  void allocatingUsesOnlyFreeMoneyOnTheLinkedAccountAndNeverPostsToBank() {
    service.allocate(1L, allocation("100.25"));
    var captured = ArgumentCaptor.forClass(ReserveMovement.class);
    verify(ledger).save(captured.capture());
    assertEquals(new BigDecimal("100.25"), captured.getValue().getAmount());
    assertEquals(TODAY, captured.getValue().getFinancialDate());
    assertSame(goal, captured.getValue().getReserve());
    var order = inOrder(reserves, accounts, ledger);
    order.verify(reserves).lock(1L);
    order.verify(accounts).lock(10L);
    order.verify(ledger).reservedOnAccount(10L, TODAY);
    order.verify(ledger).save(any());
    verify(movements, never()).save(any());
    verify(accounts, never()).transfer(any());
  }

  @Test
  void reservationsOnOtherGoalsReduceAvailableMoney() {
    when(ledger.reservedOnAccount(10L, TODAY)).thenReturn(new BigDecimal("950.00"));
    assertThrows(BusinessException.class, () -> service.allocate(1L, allocation("50.01")));
    service.allocate(1L, allocation("50.00"));
    verify(ledger, times(1)).save(any());
  }

  @Test
  void inactiveGoalsAndAccountsRejectNewAllocations() {
    ReflectionTestUtils.setField(goal, "active", false);
    assertThrows(BusinessException.class, () -> service.allocate(1L, allocation("10")));
    ReflectionTestUtils.setField(goal, "active", true);
    ReflectionTestUtils.setField(account, "active", false);
    assertThrows(BusinessException.class, () -> service.allocate(1L, allocation("10")));
    verify(ledger, never()).save(any());
  }

  @Test
  void releaseWorksForInactiveAccountAndGoalWithoutCreatingIncome() {
    ReflectionTestUtils.setField(goal, "active", false);
    ReflectionTestUtils.setField(account, "active", false);
    service.release(1L, allocation("75.39"));
    var captured = ArgumentCaptor.forClass(ReserveMovement.class);
    verify(ledger).save(captured.capture());
    assertEquals(new BigDecimal("-75.39"), captured.getValue().getAmount());
    assertEquals(ReserveMovement.Kind.RELEASE, captured.getValue().getKind());
    verifyNoInteractions(movements);
  }

  @Test
  void releaseCannotExceedThisGoalEvenWhenTheBankHasFunds() {
    assertThrows(BusinessException.class, () -> service.release(1L, allocation("200.01")));
    verify(ledger, never()).save(any());
  }

  @Test
  void accountCannotChangeAfterAnyHistoryEvenIfItWasReversed() {
    when(ledger.existsByReserveId(1L)).thenReturn(true);
    var f = form();
    f.setAccountId(20L);
    assertThrows(BusinessException.class, () -> service.save(1L, f));
    verify(accounts, never()).lock(20L);
  }

  @Test
  void duplicateNamesAndStaleVersionsAreRejected() {
    var f = form();
    f.setVersion(5L);
    assertThrows(BusinessException.class, () -> service.save(1L, f));
    f.setVersion(0L);
    when(reserves.duplicate(f.getName(), 10L, 1L)).thenReturn(true);
    assertThrows(BusinessException.class, () -> service.save(1L, f));
  }

  @Test
  void progressIsRoundedAndCanExceedTheGoalWithoutNegativeRemainder() {
    var f = form();
    f.setTargetDate(TODAY.minusDays(1));
    goal.update(f, account);
    when(ledger.balance(1L, TODAY)).thenReturn(new BigDecimal("100.00"));
    var v = service.get(1L);
    assertEquals(new BigDecimal("33.33"), v.progress());
    assertTrue(v.overdue());
    when(ledger.balance(1L, TODAY)).thenReturn(new BigDecimal("350.00"));
    v = service.get(1L);
    assertEquals(Money.ZERO, v.remaining());
    assertEquals(new BigDecimal("116.67"), v.progress());
    assertFalse(v.overdue());
  }

  @Test
  void yieldLinksTheEntireExistingReceiptWithoutCreatingAnotherIncomeOrCashMovement() {
    var source =
        new AccountMovement(
            account,
            new BigDecimal("10.10"),
            TODAY.minusDays(1),
            "Rendimento",
            AccountMovement.Kind.INCOME,
            entry(EntryKind.INCOME),
            null,
            UUID.randomUUID());
    ReflectionTestUtils.setField(source, "id", 30L);
    when(movements.eligibleReserveYield(30L, 10L)).thenReturn(Optional.of(source));
    var f = new YieldForm();
    f.setSourceMovementId(30L);
    f.setDescription("Rendimento identificado");
    service.linkYield(1L, f);
    var captured = ArgumentCaptor.forClass(ReserveMovement.class);
    verify(ledger).save(captured.capture());
    assertEquals(new BigDecimal("10.10"), captured.getValue().getAmount());
    assertSame(source, captured.getValue().getSourceMovement());
    assertEquals(ReserveMovement.Kind.YIELD, captured.getValue().getKind());
    assertEquals(TODAY, captured.getValue().getFinancialDate());
    assertEquals(TODAY.minusDays(1), source.getFinancialDate());
    verify(movements, never()).save(any());
  }

  @Test
  void reusedOrWrongAccountReceiptAndAlreadySpentIncomeAreRejected() {
    var f = new YieldForm();
    f.setSourceMovementId(30L);
    f.setDescription("Rendimento");
    assertThrows(BusinessException.class, () -> service.linkYield(1L, f));
    var source =
        new AccountMovement(
            account,
            new BigDecimal("900.00"),
            TODAY,
            "Rendimento",
            AccountMovement.Kind.INCOME,
            entry(EntryKind.INCOME),
            null,
            UUID.randomUUID());
    when(movements.eligibleReserveYield(30L, 10L)).thenReturn(Optional.of(source));
    assertThrows(BusinessException.class, () -> service.linkYield(1L, f));
    verify(ledger, never()).save(any());
  }

  @Test
  void reversalRejectsNegativeHistoricalBalanceEvenWhenTodayWouldBeNonnegative() {
    var original = record(1, "100.00", ReserveMovement.Kind.ALLOCATE, TODAY.minusDays(2));
    var release = record(2, "-100.00", ReserveMovement.Kind.RELEASE, TODAY.minusDays(1));
    var later = record(3, "100.00", ReserveMovement.Kind.ALLOCATE, TODAY);
    when(ledger.findById(1L)).thenReturn(Optional.of(original));
    when(ledger.findByReserveIdOrderByFinancialDateAscIdAsc(1L))
        .thenReturn(List.of(original, release, later));
    assertThrows(BusinessException.class, () -> service.reverse(1L, 1L, correction()));
    verify(ledger, never()).save(any());
  }

  @Test
  void correctingDependentReleaseFirstAllowsReversalOfAllocation() {
    var original = record(1, "100.00", ReserveMovement.Kind.ALLOCATE, TODAY.minusDays(1));
    var release = record(2, "-100.00", ReserveMovement.Kind.RELEASE, TODAY);
    var releaseCorrection = release.reversal("Correção", UUID.randomUUID());
    when(ledger.findById(1L)).thenReturn(Optional.of(original));
    when(ledger.findByReserveIdOrderByFinancialDateAscIdAsc(1L))
        .thenReturn(List.of(original, release, releaseCorrection));
    service.reverse(1L, 1L, correction());
    var captured = ArgumentCaptor.forClass(ReserveMovement.class);
    verify(ledger).save(captured.capture());
    assertSame(original, captured.getValue().getReversalOf());
    assertEquals(TODAY.minusDays(1), captured.getValue().getFinancialDate());
    assertEquals(new BigDecimal("-100.00"), captured.getValue().getAmount());
  }

  @Test
  void reversalOfReleaseRequiresFreeFundsEvenInInactiveAccount() {
    var original = record(1, "-200.00", ReserveMovement.Kind.RELEASE, TODAY.minusDays(1));
    when(ledger.findById(1L)).thenReturn(Optional.of(original));
    ReflectionTestUtils.setField(account, "active", false);
    when(ledger.reservedOnAccount(10L, TODAY)).thenReturn(new BigDecimal("900.00"));
    assertThrows(BusinessException.class, () -> service.reverse(1L, 1L, correction()));
    when(ledger.reservedOnAccount(10L, TODAY)).thenReturn(new BigDecimal("700.00"));
    when(ledger.findByReserveIdOrderByFinancialDateAscIdAsc(1L))
        .thenReturn(
            List.of(
                record(2, "200.00", ReserveMovement.Kind.ALLOCATE, TODAY.minusDays(2)), original));
    service.reverse(1L, 1L, correction());
    var captured = ArgumentCaptor.forClass(ReserveMovement.class);
    verify(ledger).save(captured.capture());
    assertEquals(new BigDecimal("200.00"), captured.getValue().getAmount());
  }

  @Test
  void reversalCannotRepeatOrTargetAReversalOrAnotherGoal() {
    var original = record(1, "100.00", ReserveMovement.Kind.ALLOCATE, TODAY);
    when(ledger.findById(1L)).thenReturn(Optional.of(original));
    when(ledger.existsByReversalOfId(1L)).thenReturn(true);
    assertThrows(BusinessException.class, () -> service.reverse(1L, 1L, correction()));
    when(ledger.existsByReversalOfId(1L)).thenReturn(false);
    when(ledger.findById(1L))
        .thenReturn(Optional.of(original.reversal("Correção", UUID.randomUUID())));
    assertThrows(BusinessException.class, () -> service.reverse(1L, 1L, correction()));
    verify(ledger, never()).save(any());
  }

  @Test
  void historyShowsDailyClosingBalancesAndPreservesOriginalAndReversal() {
    var allocate = record(1, "100.00", ReserveMovement.Kind.ALLOCATE, TODAY.minusDays(1));
    var release = record(2, "-20.00", ReserveMovement.Kind.RELEASE, TODAY);
    var reversal = release.reversal("Correção", UUID.randomUUID());
    ReflectionTestUtils.setField(reversal, "id", 3L);
    when(ledger.findByReserveIdOrderByFinancialDateAscIdAsc(1L))
        .thenReturn(List.of(allocate, release, reversal));
    var rows = service.history(1L);
    assertEquals(3, rows.size());
    assertEquals(new BigDecimal("100.00"), rows.get(1).balance());
    assertEquals(rows.get(1).balance(), rows.get(2).balance());
    assertFalse(rows.get(1).reversible());
    assertFalse(rows.get(2).reversible());
    assertEquals(2L, rows.get(2).reversalOf());
  }

  @Test
  void correctingYieldRemovesItsIdentificationWithoutReversingTheReceipt() {
    var source =
        new AccountMovement(
            account,
            new BigDecimal("10.10"),
            TODAY.minusDays(2),
            "Rendimento",
            AccountMovement.Kind.INCOME,
            entry(EntryKind.INCOME),
            null,
            UUID.randomUUID());
    var original =
        new ReserveMovement(
            goal,
            new BigDecimal("10.10"),
            ReserveMovement.Kind.YIELD,
            TODAY.minusDays(1),
            "Vínculo original",
            source,
            UUID.randomUUID());
    ReflectionTestUtils.setField(original, "id", 1L);
    when(ledger.findById(1L)).thenReturn(Optional.of(original));
    when(ledger.findByReserveIdOrderByFinancialDateAscIdAsc(1L)).thenReturn(List.of(original));
    when(ledger.balance(1L, TODAY)).thenReturn(new BigDecimal("10.10"));
    assertEquals(new BigDecimal("10.10"), service.get(1L).netYield());
    service.reverse(1L, 1L, correction());
    var captured = ArgumentCaptor.forClass(ReserveMovement.class);
    verify(ledger).save(captured.capture());
    var reversal = captured.getValue();
    assertSame(original, reversal.getReversalOf());
    assertNull(reversal.getSourceMovement());
    assertSame(source, original.getSourceMovement());
    when(ledger.findByReserveIdOrderByFinancialDateAscIdAsc(1L))
        .thenReturn(List.of(original, reversal));
    when(ledger.balance(1L, TODAY)).thenReturn(Money.ZERO);
    assertEquals(Money.ZERO, service.get(1L).netYield());
    verify(movements, never()).save(any());
  }

  @Test
  void staleAllocationFormsCannotUseAnAccountChangedInAnotherWindow() {
    var f = allocation("100.00");
    f.setVersion(3L);
    assertThrows(BusinessException.class, () -> service.allocate(1L, f));
    assertThrows(BusinessException.class, () -> service.release(1L, f));
    var yieldForm = new YieldForm();
    yieldForm.setVersion(3L);
    assertThrows(BusinessException.class, () -> service.linkYield(1L, yieldForm));
    verify(ledger, never()).save(any());
    verify(accounts, never()).lock(anyLong());
  }

  @Test
  void sameOperationKeyNeverRepeatsEffects() {
    when(operations.claim(any(), any())).thenReturn(false);
    service.save(null, form());
    service.allocate(1L, allocation("10"));
    service.release(1L, allocation("10"));
    service.linkYield(1L, new YieldForm());
    service.reverse(1L, 1L, correction());
    verifyNoInteractions(reserves, accounts, ledger, movements);
  }
}
