package br.com.descomplicado.financas.category;

import static br.com.descomplicado.financas.shared.FinancialFixtures.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import br.com.descomplicado.financas.shared.*;
import br.com.descomplicado.financas.transaction.*;
import java.util.*;
import org.junit.jupiter.api.*;

class CategoryServiceTest {
  CategoryRepository categories = mock(CategoryRepository.class);
  EntryRepository entries = mock(EntryRepository.class);
  OperationGuard operations = mock(OperationGuard.class);
  CategoryService service = new CategoryService(categories, entries, operations);

  @BeforeEach
  void setup() {
    when(operations.claim(any(), any())).thenReturn(true);
  }

  @Test
  void linkedCategoryCanBeDeactivatedButCannotChangeKind() {
    var category = category(EntryKind.EXPENSE);
    when(categories.lock(2L)).thenReturn(Optional.of(category));
    when(entries.existsByCategoryId(2L)).thenReturn(true);
    var form = new CategoryForm();
    form.setName(category.getName());
    form.setKind(EntryKind.INCOME);
    assertThrows(BusinessException.class, () -> service.save(2L, form));
    form.setKind(EntryKind.EXPENSE);
    form.setActive(false);
    service.save(2L, form);
    assertFalse(category.isActive());
    assertEquals(EntryKind.EXPENSE, category.getKind());
  }

  @Test
  void duplicateNameAndKindIsRejected() {
    var form = new CategoryForm();
    form.setName("Repetida");
    when(categories.duplicate("Repetida", EntryKind.EXPENSE, null)).thenReturn(true);
    assertThrows(BusinessException.class, () -> service.save(null, form));
    verify(categories, never()).save(any());
  }
}
