package br.com.descomplicado.financas.financing;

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

class FinancingServiceTest {
  FinancingRepository contracts = mock(FinancingRepository.class);
  EntryRepository entries = mock(EntryRepository.class);
  EntryService entryService = mock(EntryService.class);
  CategoryRepository categories = mock(CategoryRepository.class);
  AccountService accounts = mock(AccountService.class);
  OperationGuard operations = mock(OperationGuard.class);
  FinancingService service =
      new FinancingService(contracts, entries, entryService, categories, accounts, operations);

  FinancingForm form() {
    var f = new FinancingForm();
    f.setDescription("Contrato sintético");
    f.setTotalNominal(new BigDecimal("100.00"));
    f.setInstallments(3);
    f.setFirstDueDate(LocalDate.of(2024, 1, 31));
    f.setCategoryId(2L);
    f.setAccountId(10L);
    return f;
  }

  @BeforeEach
  void setup() {
    when(operations.claim(any(), any())).thenReturn(true);
    when(categories.lock(2L)).thenReturn(Optional.of(category(EntryKind.EXPENSE)));
    when(accounts.lock(10L)).thenReturn(account(10, "1000"));
    when(contracts.saveAndFlush(any()))
        .thenAnswer(
            i -> {
              var c = (FinancingContract) i.getArgument(0);
              ReflectionTestUtils.setField(c, "id", 7L);
              return c;
            });
  }

  @Test
  void contractCreatesOnlyPendingInstallmentsWithExactTotalAndAdjustedDates() {
    service.create(form());
    var capture = ArgumentCaptor.forClass(FinancialEntry.class);
    verify(entries, times(3)).save(capture.capture());
    var list = capture.getAllValues();
    assertEquals(new BigDecimal("33.34"), list.getFirst().getExpectedAmount());
    assertEquals(
        new BigDecimal("100.00"),
        list.stream().map(FinancialEntry::getExpectedAmount).reduce(Money.ZERO, BigDecimal::add));
    assertEquals(LocalDate.of(2024, 2, 29), list.get(1).getDueDate());
    assertEquals(LocalDate.of(2024, 3, 31), list.get(2).getDueDate());
    for (var e : list) {
      assertEquals(7L, e.getFinancingId());
      assertEquals(EntryStatus.PENDING, e.getStatus());
      assertEquals(1, e.getCompetence().getDayOfMonth());
    }
    verify(accounts, never()).validatePosting(any(), any());
  }

  @Test
  void duplicateOperationDoesNotCreateAnotherContract() {
    when(operations.claim(any(), any())).thenReturn(false);
    service.create(form());
    verifyNoInteractions(contracts, entries, categories, accounts);
  }

  @Test
  void wrongCategoryAndInactiveAccountAreRejected() {
    when(categories.lock(2L)).thenReturn(Optional.of(category(EntryKind.INCOME)));
    assertThrows(BusinessException.class, () -> service.create(form()));
    when(categories.lock(2L)).thenReturn(Optional.of(category(EntryKind.EXPENSE)));
    var a = account(10, "1000");
    ReflectionTestUtils.setField(a, "active", false);
    when(accounts.lock(10L)).thenReturn(a);
    assertThrows(BusinessException.class, () -> service.create(form()));
    verify(entries, never()).save(any());
  }
}
