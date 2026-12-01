package br.com.descomplicado.financas.recurrence;

import static br.com.descomplicado.financas.shared.FinancialFixtures.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import br.com.descomplicado.financas.account.*;
import br.com.descomplicado.financas.category.*;
import br.com.descomplicado.financas.shared.*;
import br.com.descomplicado.financas.transaction.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

class RecurrenceServiceTest {
  RecurrenceRepository rules = mock(RecurrenceRepository.class);
  EntryRepository entries = mock(EntryRepository.class);
  CategoryRepository categories = mock(CategoryRepository.class);
  AccountService accounts = mock(AccountService.class);
  OperationGuard operations = mock(OperationGuard.class);
  RecurrenceService service =
      new RecurrenceService(rules, entries, categories, accounts, operations, CLOCK);
  Category category = category(EntryKind.EXPENSE);
  BankAccount account = account(10, "1000");

  RecurrenceForm form() {
    var f = new RecurrenceForm();
    f.setDescription("Aluguel sintético");
    f.setAmount(new BigDecimal("120.37"));
    f.setCategoryId(2L);
    f.setAccountId(10L);
    f.setStartMonth(YearMonth.of(2026, 12));
    f.setDueDay(31);
    return f;
  }

  RecurrenceRule rule(RecurrenceForm f) {
    var r = new RecurrenceRule(f, category, account);
    ReflectionTestUtils.setField(r, "id", 1L);
    ReflectionTestUtils.setField(r, "version", 0L);
    return r;
  }

  @BeforeEach
  void setup() {
    when(operations.claim(any(), any())).thenReturn(true);
    when(categories.lock(2L)).thenReturn(Optional.of(category));
    when(accounts.lock(10L)).thenReturn(account);
  }

  @Test
  void endOfMonthAdjustmentRestoresOriginalDayAndHandlesLeapYears() {
    var f = form();
    f.setStartMonth(YearMonth.of(2024, 1));
    var r = rule(f);
    assertEquals(LocalDate.of(2024, 2, 29), r.occurrence(YearMonth.of(2024, 2)).getDueDate());
    assertEquals(LocalDate.of(2024, 3, 31), r.occurrence(YearMonth.of(2024, 3)).getDueDate());
    assertEquals(LocalDate.of(2025, 2, 28), r.occurrence(YearMonth.of(2025, 2)).getDueDate());
  }

  @Test
  void intervalAndInclusiveEndRespectTheStartMonth() {
    var f = form();
    f.setIntervalMonths(3);
    f.setEndMonth(YearMonth.of(2027, 6));
    var r = rule(f);
    assertTrue(r.occurs(YearMonth.of(2027, 6)));
    assertFalse(r.occurs(YearMonth.of(2027, 9)));
    assertFalse(r.occurs(YearMonth.of(2027, 1)));
    assertFalse(r.occurs(YearMonth.of(2026, 9)));
  }

  @Test
  void recoveryIncludesMissedMonthsAndNeverChangesCash() {
    var f = form();
    f.setStartMonth(YearMonth.of(2026, 10));
    var r = rule(f);
    when(rules.lock(1L)).thenReturn(Optional.of(r));
    assertEquals(14, service.recover(1L));
    var captured = ArgumentCaptor.forClass(FinancialEntry.class);
    verify(entries, times(14)).save(captured.capture());
    assertEquals(LocalDate.of(2026, 10, 31), captured.getAllValues().getFirst().getDueDate());
    for (var e : captured.getAllValues()) {
      assertEquals(EntryStatus.PENDING, e.getStatus());
      assertNull(e.getActualAmount());
      assertEquals(1L, e.getRecurrenceId());
    }
    verify(accounts, never()).validatePosting(any(), any());
  }

  @Test
  void identityRemainsReservedForCompletedCancelledAndEditedOccurrences() {
    var r = rule(form());
    when(rules.lock(1L)).thenReturn(Optional.of(r));
    when(entries.existsByRecurrenceIdAndRecurrenceMonth(eq(1L), any())).thenReturn(true);
    assertEquals(0, service.recover(1L));
    verify(entries, never()).save(any());
  }

  @Test
  void editChangesOnlyNotYetGeneratedOccurrences() {
    var r = rule(form());
    when(rules.lock(1L)).thenReturn(Optional.of(r));
    when(entries.existsByRecurrenceIdAndRecurrenceMonth(eq(1L), any()))
        .thenAnswer(i -> !i.getArgument(1).equals(LocalDate.of(2027, 11, 1)));
    var f = form();
    f.setAmount(new BigDecimal("160.55"));
    f.setDueDay(10);
    service.save(1L, f);
    var captured = ArgumentCaptor.forClass(FinancialEntry.class);
    verify(entries).save(captured.capture());
    assertEquals(new BigDecimal("160.55"), captured.getValue().getExpectedAmount());
    assertEquals(LocalDate.of(2027, 11, 10), captured.getValue().getDueDate());
    verify(entries, never()).lock(any());
  }

  @Test
  void stoppedRulesDoNotGenerateAndCannotBeEdited() {
    var r = rule(form());
    r.stop();
    when(rules.lock(1L)).thenReturn(Optional.of(r));
    assertEquals(0, service.recover(1L));
    assertThrows(BusinessException.class, () -> service.save(1L, form()));
    verify(entries, never()).save(any());
  }

  @Test
  void staleFormsAndChangesToFrequencyAreRejected() {
    var r = rule(form());
    when(rules.lock(1L)).thenReturn(Optional.of(r));
    var f = form();
    f.setVersion(9L);
    assertThrows(BusinessException.class, () -> service.save(1L, f));
    f.setVersion(0L);
    f.setIntervalMonths(2);
    assertThrows(BusinessException.class, () -> service.save(1L, f));
  }

  @Test
  void invalidEndOrInactiveAccountStopsGeneration() {
    var f = form();
    f.setEndMonth(f.getStartMonth().minusMonths(1));
    assertThrows(BusinessException.class, () -> service.save(null, f));
    var r = rule(form());
    when(rules.lock(1L)).thenReturn(Optional.of(r));
    ReflectionTestUtils.setField(account, "active", false);
    assertThrows(BusinessException.class, () -> service.recover(1L));
    verify(entries, never()).save(any());
  }

  @Test
  void sameOperationKeyDoesNotRepeatSaveOrGeneration() {
    when(operations.claim(any(), any())).thenReturn(false);
    service.save(null, form());
    assertEquals(0, service.generate(1L, UUID.randomUUID()));
    verifyNoInteractions(rules, entries, categories, accounts);
  }

  @Test
  void recoveryContinuesAfterAnIsolatedRuleFailure() {
    var recovery = new RecurrenceRecovery(rules, service);
    when(rules.activeIds()).thenReturn(List.of(1L, 2L));
    var next = rule(form());
    when(rules.lock(2L)).thenReturn(Optional.of(next));
    recovery.recover();
    verify(rules).lock(2L);
    verify(entries, times(12)).save(any());
  }
}
