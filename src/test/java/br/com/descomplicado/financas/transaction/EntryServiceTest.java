package br.com.descomplicado.financas.transaction;

import static br.com.descomplicado.financas.shared.FinancialFixtures.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import br.com.descomplicado.financas.account.*;
import br.com.descomplicado.financas.category.*;
import br.com.descomplicado.financas.shared.*;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;

class EntryServiceTest {
  EntryRepository entries;
  CategoryRepository categories;
  AccountService accounts;
  MovementRepository movements;
  OperationGuard operations;
  EntryService service;

  @BeforeEach
  void setup() {
    entries = mock(EntryRepository.class);
    categories = mock(CategoryRepository.class);
    accounts = mock(AccountService.class);
    movements = mock(MovementRepository.class);
    operations = mock(OperationGuard.class);
    service = new EntryService(entries, categories, accounts, movements, operations, CLOCK);
    when(operations.claim(any(), any())).thenReturn(true);
  }

  SettlementForm settlement() {
    var f = new SettlementForm();
    f.setDate(TODAY);
    f.setAmount(new BigDecimal("87.65"));
    return f;
  }

  @ParameterizedTest
  @EnumSource(EntryKind.class)
  void confirmationUsesActualValueAndCorrectCashDirection(EntryKind kind) {
    var e = entry(kind);
    when(entries.lock(1L)).thenReturn(Optional.of(e));
    when(accounts.lock(10L)).thenReturn(e.getAccount());
    service.settle(1L, kind, settlement());
    assertEquals(EntryStatus.COMPLETED, e.getStatus());
    assertEquals(new BigDecimal("87.65"), e.getActualAmount());
    assertEquals(new BigDecimal("100.00"), e.getExpectedAmount());
    var saved = ArgumentCaptor.forClass(AccountMovement.class);
    verify(movements).save(saved.capture());
    assertEquals(
        new BigDecimal(kind == EntryKind.INCOME ? "87.65" : "-87.65"),
        saved.getValue().getAmount());
    assertThrows(BusinessException.class, () -> service.settle(1L, kind, settlement()));
    verify(movements, times(1)).save(any());
  }

  @Test
  void recurringForecastCannotBeDeletedAndItsIdentitySurvivesCancellation() {
    var e = entry(EntryKind.EXPENSE);
    e.identifyOccurrence(7L, TODAY.withDayOfMonth(1));
    when(entries.lock(1L)).thenReturn(Optional.of(e));
    assertThrows(
        BusinessException.class, () -> service.delete(1L, EntryKind.EXPENSE, UUID.randomUUID()));
    service.cancel(1L, EntryKind.EXPENSE, UUID.randomUUID());
    assertEquals(EntryStatus.CANCELLED, e.getStatus());
    assertEquals(7L, e.getRecurrenceId());
    verify(entries, never()).delete(any(FinancialEntry.class));
  }

  @Test
  void financingInstallmentCannotBeDeletedEvenWithoutMovements() {
    var e = entry(EntryKind.EXPENSE);
    e.identifyFinancing(8L, 1);
    when(entries.findById(1L)).thenReturn(Optional.of(e));
    assertTrue(service.get(1L, EntryKind.EXPENSE).linkedForecast());
    when(entries.lock(1L)).thenReturn(Optional.of(e));
    assertThrows(
        BusinessException.class,
        () -> service.delete(1L, EntryKind.EXPENSE, java.util.UUID.randomUUID()));
    verify(entries, never()).delete(any(FinancialEntry.class));
  }

  @Test
  void receiptCannotBeReversedUntilItsYieldAllocationHasBeenCorrected() {
    var e = entry(EntryKind.INCOME);
    e.settle(new BigDecimal("10.10"), TODAY);
    when(entries.lock(1L)).thenReturn(Optional.of(e));
    when(accounts.lock(10L)).thenReturn(e.getAccount());
    var original =
        new AccountMovement(
            e.getAccount(),
            new BigDecimal("10.10"),
            TODAY,
            "Rendimento",
            AccountMovement.Kind.INCOME,
            e,
            null,
            java.util.UUID.randomUUID());
    org.springframework.test.util.ReflectionTestUtils.setField(original, "id", 30L);
    when(movements.unreversedEntry(1L)).thenReturn(List.of(original));
    when(movements.hasActiveReserveYield(30L)).thenReturn(true);
    assertThrows(
        BusinessException.class,
        () -> service.reverse(1L, EntryKind.INCOME, java.util.UUID.randomUUID()));
    assertEquals(EntryStatus.COMPLETED, e.getStatus());
    verify(movements, never()).save(any());
    when(movements.hasActiveReserveYield(30L)).thenReturn(false);
    service.reverse(1L, EntryKind.INCOME, java.util.UUID.randomUUID());
    assertEquals(EntryStatus.PENDING, e.getStatus());
    verify(movements).save(any());
  }

  @Test
  void retryOfSameConfirmationDoesNotPostAgain() {
    when(operations.claim(any(), any())).thenReturn(false);
    service.settle(1L, EntryKind.EXPENSE, settlement());
    verifyNoInteractions(entries, accounts, movements);
  }

  @Test
  void editingCompletedOrCancelledEntriesIsRejected() {
    var e = entry(EntryKind.EXPENSE);
    e.settle(new BigDecimal("100"), TODAY);
    when(entries.lock(1L)).thenReturn(Optional.of(e));
    assertThrows(BusinessException.class, () -> service.save(1L, EntryKind.EXPENSE, entryForm()));
    e.reopen();
    e.cancel();
    assertThrows(
        BusinessException.class, () -> service.settle(1L, EntryKind.EXPENSE, settlement()));
  }

  @Test
  void newForecastDoesNotCreateCashMovement() {
    var c = category(EntryKind.EXPENSE);
    when(categories.lock(2L)).thenReturn(Optional.of(c));
    when(accounts.lock(10L)).thenReturn(account(10L, "1000"));
    service.save(null, EntryKind.EXPENSE, entryForm());
    var saved = ArgumentCaptor.forClass(FinancialEntry.class);
    verify(entries).save(saved.capture());
    assertEquals(EntryStatus.PENDING, saved.getValue().getStatus());
    assertNull(saved.getValue().getActualAmount());
    verifyNoInteractions(movements);
  }

  @Test
  void incomeCannotUseExpenseCategory() {
    when(categories.lock(2L)).thenReturn(Optional.of(category(EntryKind.EXPENSE)));
    assertThrows(BusinessException.class, () -> service.save(null, EntryKind.INCOME, entryForm()));
    verify(entries, never()).save(any());
  }

  @Test
  void reversingRealizationPreservesOriginalAndReopensEntry() {
    var e = entry(EntryKind.EXPENSE);
    e.settle(new BigDecimal("87.65"), TODAY.minusDays(2));
    var original =
        new AccountMovement(
            e.getAccount(),
            new BigDecimal("-87.65"),
            e.getActualDate(),
            e.getDescription(),
            AccountMovement.Kind.EXPENSE,
            e,
            null,
            UUID.randomUUID());
    when(entries.lock(1L)).thenReturn(Optional.of(e));
    when(movements.unreversedEntry(1L)).thenReturn(List.of(original));
    service.reverse(1L, EntryKind.EXPENSE, UUID.randomUUID());
    assertEquals(EntryStatus.PENDING, e.getStatus());
    assertNull(e.getActualAmount());
    var saved = ArgumentCaptor.forClass(AccountMovement.class);
    verify(movements).save(saved.capture());
    assertSame(original, saved.getValue().getReversalOf());
    assertEquals(original.getFinancialDate(), saved.getValue().getFinancialDate());
    assertEquals(new BigDecimal("87.65"), saved.getValue().getAmount());
    verify(entries, never()).delete(any(FinancialEntry.class));
  }

  @Test
  void deletionWithAnyFinancialHistoryIsBlocked() {
    var e = entry(EntryKind.EXPENSE);
    when(entries.lock(1L)).thenReturn(Optional.of(e));
    when(movements.existsByEntryId(1L)).thenReturn(true);
    assertThrows(
        BusinessException.class, () -> service.delete(1L, EntryKind.EXPENSE, UUID.randomUUID()));
    verify(entries, never()).delete(any(FinancialEntry.class));
    service.cancel(1L, EntryKind.EXPENSE, UUID.randomUUID());
    assertEquals(EntryStatus.CANCELLED, e.getStatus());
  }

  @Test
  void pristineForecastCanBeDeleted() {
    var e = entry(EntryKind.INCOME);
    when(entries.lock(1L)).thenReturn(Optional.of(e));
    service.delete(1L, EntryKind.INCOME, UUID.randomUUID());
    verify(entries).delete(e);
    verify(movements, never()).save(any());
  }

  @Test
  void staleFormCannotOverwriteChanges() {
    var e = entry(EntryKind.EXPENSE);
    when(entries.lock(1L)).thenReturn(Optional.of(e));
    var f = entryForm();
    f.setVersion(99L);
    assertThrows(BusinessException.class, () -> service.save(1L, EntryKind.EXPENSE, f));
    verifyNoInteractions(categories);
  }

  @Test
  void wrongRouteCannotSettleAnotherKind() {
    when(entries.lock(1L)).thenReturn(Optional.of(entry(EntryKind.INCOME)));
    assertThrows(
        BusinessException.class, () -> service.settle(1L, EntryKind.EXPENSE, settlement()));
    verifyNoInteractions(movements);
  }
}
