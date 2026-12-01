package br.com.descomplicado.financas.shared;

import br.com.descomplicado.financas.account.*;
import br.com.descomplicado.financas.category.*;
import br.com.descomplicado.financas.transaction.*;
import java.math.BigDecimal;
import java.time.*;
import org.springframework.test.util.ReflectionTestUtils;

public final class FinancialFixtures {
  public static final LocalDate TODAY = LocalDate.of(2026, 12, 15);
  public static final Clock CLOCK =
      Clock.fixed(
          TODAY.atStartOfDay(ZoneId.of("America/Fortaleza")).toInstant(),
          ZoneId.of("America/Fortaleza"));

  private FinancialFixtures() {}

  public static AccountForm accountForm(String opening) {
    var f = new AccountForm();
    f.setName("Conta sintética");
    f.setInstitution("Instituição sintética");
    f.setOpeningBalance(new BigDecimal(opening));
    f.setOpeningDate(TODAY.withDayOfMonth(1));
    return f;
  }

  public static BankAccount account(long id, String opening) {
    var a = new BankAccount(accountForm(opening));
    ReflectionTestUtils.setField(a, "id", id);
    ReflectionTestUtils.setField(a, "version", 0L);
    return a;
  }

  public static Category category(EntryKind kind) {
    var f = new CategoryForm();
    f.setName("Categoria sintética");
    f.setKind(kind);
    var c = new Category(f);
    ReflectionTestUtils.setField(c, "id", kind == EntryKind.INCOME ? 1L : 2L);
    ReflectionTestUtils.setField(c, "version", 0L);
    return c;
  }

  public static EntryForm entryForm() {
    var f = new EntryForm();
    f.setDescription("Lançamento sintético");
    f.setExpectedAmount(new BigDecimal("100.00"));
    f.setCategoryId(2L);
    f.setAccountId(10L);
    f.setDueDate(TODAY);
    f.setCompetence(YearMonth.from(TODAY));
    return f;
  }

  public static FinancialEntry entry(EntryKind kind) {
    var e = new FinancialEntry(kind, entryForm(), category(kind), account(10L, "1000.00"));
    ReflectionTestUtils.setField(e, "id", 1L);
    ReflectionTestUtils.setField(e, "version", 0L);
    return e;
  }
}
