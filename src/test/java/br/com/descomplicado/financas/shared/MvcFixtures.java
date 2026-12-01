package br.com.descomplicado.financas.shared;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import br.com.descomplicado.financas.account.*;
import br.com.descomplicado.financas.category.*;
import br.com.descomplicado.financas.transaction.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.springframework.context.annotation.*;

/** Dados sintéticos, exclusivamente para renderização de testes. */
@Configuration
public class MvcFixtures {
  @Bean
  br.com.descomplicado.financas.creditcard.CardService cardService() {
    var service = mock(br.com.descomplicado.financas.creditcard.CardService.class);
    var card =
        new br.com.descomplicado.financas.creditcard.CardService.CardView(
            1L,
            "Cartão sintético",
            new BigDecimal("5000.00"),
            20,
            28,
            true,
            new BigDecimal("100.00"),
            new BigDecimal("4900.00"));
    var open =
        new br.com.descomplicado.financas.creditcard.CardService.InvoiceView(
            1L,
            1L,
            card.name(),
            TODAY.withDayOfMonth(1),
            TODAY.withDayOfMonth(20),
            TODAY.withDayOfMonth(28),
            new BigDecimal("100.00"),
            false,
            null,
            null);
    var paid =
        new br.com.descomplicado.financas.creditcard.CardService.InvoiceView(
            2L,
            1L,
            card.name(),
            TODAY.minusMonths(1).withDayOfMonth(1),
            TODAY.minusMonths(1).withDayOfMonth(20),
            TODAY.minusMonths(1).withDayOfMonth(28),
            new BigDecimal("50.00"),
            true,
            new BigDecimal("50.00"),
            TODAY.minusMonths(1));
    when(service.list()).thenReturn(List.of(card));
    when(service.get(anyLong())).thenReturn(card);
    when(service.form(anyLong()))
        .thenAnswer(
            i -> {
              var f = new br.com.descomplicado.financas.creditcard.CardForm();
              f.setName(card.name());
              f.setCreditLimit(card.creditLimit());
              return f;
            });
    when(service.invoices()).thenReturn(List.of(open, paid));
    when(service.invoice(anyLong())).thenAnswer(i -> ((Long) i.getArgument(0)) == 2L ? paid : open);
    when(service.invoiceCharges(anyLong()))
        .thenReturn(
            List.of(
                new br.com.descomplicado.financas.creditcard.CardService.ChargeView(
                    1L, "Compra sintética", "Alimentação", 1, 3, new BigDecimal("100.00"), false)));
    when(service.purchases(anyLong()))
        .thenReturn(
            List.of(
                new br.com.descomplicado.financas.creditcard.CardService.PurchaseView(
                    1L,
                    "Compra sintética",
                    "Alimentação",
                    new BigDecimal("300.00"),
                    TODAY,
                    3,
                    TODAY.withDayOfMonth(1),
                    TODAY.withDayOfMonth(1),
                    null,
                    false,
                    null)));
    when(service.consumption(any()))
        .thenReturn(
            List.of(
                new br.com.descomplicado.financas.creditcard.CardService.Consumption(
                    "Alimentação", new BigDecimal("100.00"))));
    when(service.pendingCash(any(), any()))
        .thenAnswer(
            i -> {
              LocalDate start = i.getArgument(0), end = i.getArgument(1);
              return !open.dueDate().isAfter(end)
                      && (start == null || !open.dueDate().isBefore(start))
                  ? open.total()
                  : Money.ZERO;
            });
    return service;
  }

  @Bean
  br.com.descomplicado.financas.financing.FinancingService financingService() {
    var service = mock(br.com.descomplicado.financas.financing.FinancingService.class);
    var c =
        new br.com.descomplicado.financas.financing.FinancingService.ContractView(
            1L,
            "Contrato sintético",
            new BigDecimal("1200.00"),
            12,
            TODAY,
            new BigDecimal("1100.00"),
            new BigDecimal("90.00"),
            11,
            0);
    when(service.list()).thenReturn(List.of(c));
    when(service.get(anyLong())).thenReturn(c);
    when(service.installments(anyLong()))
        .thenReturn(
            List.of(
                entry(1L, EntryKind.EXPENSE, EntryStatus.PENDING),
                entry(2L, EntryKind.EXPENSE, EntryStatus.COMPLETED)));
    return service;
  }

  @Bean
  br.com.descomplicado.financas.recurrence.RecurrenceService recurrenceService() {
    var service = mock(br.com.descomplicado.financas.recurrence.RecurrenceService.class);
    when(service.list())
        .thenReturn(
            List.of(
                new br.com.descomplicado.financas.recurrence.RecurrenceService.RuleView(
                    1L,
                    "Recorrência sintética",
                    EntryKind.EXPENSE,
                    new BigDecimal("75.50"),
                    "Alimentação",
                    "Conta de teste",
                    TODAY.withDayOfMonth(1),
                    null,
                    1,
                    31,
                    true,
                    true)));
    when(service.form(anyLong()))
        .thenAnswer(
            i -> {
              var f = new br.com.descomplicado.financas.recurrence.RecurrenceForm();
              f.setDescription("Recorrência sintética");
              f.setAmount(new BigDecimal("75.50"));
              f.setCategoryId(2L);
              f.setAccountId(10L);
              f.setStartMonth(YearMonth.from(TODAY));
              return f;
            });
    return service;
  }

  public static final LocalDate TODAY = LocalDate.of(2026, 12, 15);

  public static EntryView entry(Long id, EntryKind kind, EntryStatus status) {
    return new EntryView(
        id,
        kind,
        "Lançamento de teste " + id,
        new BigDecimal("100.00"),
        status == EntryStatus.COMPLETED ? new BigDecimal("90.00") : null,
        kind == EntryKind.INCOME ? 1L : 2L,
        kind == EntryKind.INCOME ? "Salário" : "Alimentação",
        10L,
        "Conta de teste",
        TODAY.minusDays(2),
        status == EntryStatus.COMPLETED ? TODAY : null,
        TODAY.withDayOfMonth(1),
        PaymentMethod.PIX,
        "Responsável de teste",
        "Observação <script>alert(1)</script>",
        status,
        status == EntryStatus.PENDING,
        status == EntryStatus.COMPLETED,
        false);
  }

  @Bean
  Clock clock() {
    return Clock.fixed(
        TODAY.atStartOfDay(ZoneId.of("America/Fortaleza")).toInstant(),
        ZoneId.of("America/Fortaleza"));
  }

  @Bean("display")
  DisplayFormats display() {
    return new DisplayFormats();
  }

  @Bean
  CategoryService categoryService() {
    var service = mock(CategoryService.class);
    when(service.list())
        .thenReturn(
            List.of(
                new CategoryView(1L, "Salário", EntryKind.INCOME, "#176b50", "cash", true),
                new CategoryView(2L, "Alimentação", EntryKind.EXPENSE, "#b45345", "basket", true),
                new CategoryView(
                    3L, "Categoria inativa", EntryKind.EXPENSE, "#b45345", "tags", false)));
    when(service.form(anyLong()))
        .thenAnswer(
            i -> {
              var f = new CategoryForm();
              f.setName("Alimentação");
              return f;
            });
    return service;
  }

  @Bean
  br.com.descomplicado.financas.reserve.ReserveService reserveService() {
    var service = mock(br.com.descomplicado.financas.reserve.ReserveService.class);
    var a =
        new br.com.descomplicado.financas.reserve.ReserveService.GoalView(
            1L,
            "Reserva sintética",
            10L,
            "Conta de teste",
            true,
            new BigDecimal("1000.00"),
            TODAY.plusMonths(3),
            "Objetivo <script>alert(1)</script>",
            true,
            new BigDecimal("200.00"),
            new BigDecimal("800.00"),
            new BigDecimal("20.00"),
            Money.ZERO,
            false,
            true,
            0L);
    var b =
        new br.com.descomplicado.financas.reserve.ReserveService.GoalView(
            2L,
            "Meta inativa",
            20L,
            "Segunda conta",
            true,
            new BigDecimal("50.00"),
            TODAY.minusDays(1),
            null,
            false,
            Money.ZERO,
            new BigDecimal("50.00"),
            Money.ZERO,
            Money.ZERO,
            true,
            false,
            0L);
    when(service.list()).thenReturn(List.of(a, b));
    when(service.get(anyLong())).thenAnswer(i -> ((Long) i.getArgument(0)) == 2L ? b : a);
    when(service.form(anyLong()))
        .thenAnswer(
            i -> {
              var f = new br.com.descomplicado.financas.reserve.ReserveForm();
              f.setName(a.name());
              f.setAccountId(10L);
              f.setTargetAmount(a.targetAmount());
              return f;
            });
    when(service.position(any()))
        .thenAnswer(
            i ->
                new br.com.descomplicado.financas.reserve.ReservePosition(
                    i.getArgument(0),
                    new BigDecimal("1090.00"),
                    new BigDecimal("200.00"),
                    new BigDecimal("890.00")));
    when(service.history(anyLong()))
        .thenReturn(
            List.of(
                new br.com.descomplicado.financas.reserve.ReserveService.LedgerView(
                    1L,
                    TODAY,
                    br.com.descomplicado.financas.reserve.ReserveMovement.Kind.ALLOCATE,
                    "Alocação sintética",
                    new BigDecimal("200.00"),
                    new BigDecimal("200.00"),
                    null,
                    null,
                    true)));
    when(service.yields(anyLong()))
        .thenReturn(
            List.of(
                new br.com.descomplicado.financas.reserve.ReserveService.YieldCandidate(
                    30L, "Rendimento sintético", new BigDecimal("10.10"), TODAY)));
    return service;
  }

  @Bean
  br.com.descomplicado.financas.report.ReportService reportService(
      EntryService entryService, AccountService accountService, Clock clock) {
    var bank = FinancialFixtures.account(10L, "1000.00");
    var second = FinancialFixtures.account(20L, "0.00");
    var bankRepository = mock(AccountRepository.class);
    when(bankRepository.findAll()).thenReturn(List.of(bank, second));
    var entry = FinancialFixtures.entry(EntryKind.INCOME);
    entry.settle(new BigDecimal("90.00"), TODAY);
    var movement =
        new AccountMovement(
            bank,
            new BigDecimal("90.00"),
            TODAY,
            "Recebimento sintético",
            AccountMovement.Kind.INCOME,
            entry,
            null,
            java.util.UUID.randomUUID());
    org.springframework.test.util.ReflectionTestUtils.setField(movement, "id", 30L);
    var movementRepository = mock(MovementRepository.class);
    when(movementRepository.forReport(any(), any(), any()))
        .thenAnswer(
            i -> {
              LocalDate start = i.getArgument(0), end = i.getArgument(1);
              Long accountId = i.getArgument(2);
              return !TODAY.isBefore(start)
                      && !TODAY.isAfter(end)
                      && (accountId == null || accountId == 10L)
                  ? List.of(movement)
                  : List.of();
            });
    when(accountService.balance(any(), any()))
        .thenAnswer(
            i -> {
              BankAccount a = i.getArgument(0);
              LocalDate date = i.getArgument(1);
              if (date.isBefore(a.getOpeningDate())) return Money.ZERO;
              return a.getOpeningBalance()
                  .add(
                      a.getId() == 10L && !date.isBefore(TODAY)
                          ? new BigDecimal("90.00")
                          : Money.ZERO);
            });
    var cardForm = new br.com.descomplicado.financas.creditcard.CardForm();
    cardForm.setName("Cartão sintético");
    cardForm.setCreditLimit(new BigDecimal("5000.00"));
    var card = new br.com.descomplicado.financas.creditcard.CreditCard(cardForm);
    org.springframework.test.util.ReflectionTestUtils.setField(card, "id", 1L);
    var purchaseForm = new br.com.descomplicado.financas.creditcard.PurchaseForm();
    purchaseForm.setDescription("Compra <script>alert(1)</script>");
    purchaseForm.setTotal(new BigDecimal("300.00"));
    purchaseForm.setPurchaseDate(TODAY);
    purchaseForm.setInstallments(3);
    var purchase =
        new br.com.descomplicado.financas.creditcard.CardPurchase(
            card,
            purchaseForm,
            FinancialFixtures.category(EntryKind.EXPENSE),
            YearMonth.from(TODAY));
    var invoice =
        new br.com.descomplicado.financas.creditcard.CardInvoice(card, YearMonth.from(TODAY));
    org.springframework.test.util.ReflectionTestUtils.setField(invoice, "id", 1L);
    var charge =
        new br.com.descomplicado.financas.creditcard.CardCharge(
            purchase, invoice, 1, new BigDecimal("100.00"));
    org.springframework.test.util.ReflectionTestUtils.setField(charge, "id", 1L);
    var chargeRepository = mock(br.com.descomplicado.financas.creditcard.ChargeRepository.class);
    when(chargeRepository.forReport(any(), any(), any()))
        .thenAnswer(
            i -> {
              LocalDate start = i.getArgument(0), end = i.getArgument(1);
              Long category = i.getArgument(2);
              return !invoice.getMonth().isBefore(start)
                      && !invoice.getMonth().isAfter(end)
                      && (category == null || category == 2L)
                  ? List.of(charge)
                  : List.of();
            });
    var allocations = mock(br.com.descomplicado.financas.reserve.ReserveMovementRepository.class);
    when(allocations.total(any()))
        .thenAnswer(
            i ->
                !((LocalDate) i.getArgument(0)).isBefore(TODAY)
                    ? new BigDecimal("200.00")
                    : Money.ZERO);
    when(allocations.reservedOnAccount(anyLong(), any()))
        .thenAnswer(
            i ->
                ((Long) i.getArgument(0)) == 10L && !((LocalDate) i.getArgument(1)).isBefore(TODAY)
                    ? new BigDecimal("200.00")
                    : Money.ZERO);
    var reportCategories = mock(br.com.descomplicado.financas.category.CategoryRepository.class);
    when(reportCategories.existsById(anyLong()))
        .thenAnswer(i -> ((Long) i.getArgument(0)) >= 1L && ((Long) i.getArgument(0)) <= 3L);
    return new br.com.descomplicado.financas.report.ReportService(
        entryService,
        chargeRepository,
        movementRepository,
        bankRepository,
        accountService,
        allocations,
        clock,
        reportCategories);
  }

  @Bean
  AccountService accountService() {
    var service = mock(AccountService.class);
    var a =
        new AccountView(
            10L,
            "Conta de teste",
            "Instituição de teste",
            AccountType.CHECKING,
            new BigDecimal("1000.00"),
            TODAY.withDayOfMonth(1),
            true,
            new BigDecimal("1090.00"),
            true,
            new BigDecimal("200.00"));
    var b =
        new AccountView(
            20L,
            "Segunda conta",
            "Instituição de teste",
            AccountType.SAVINGS,
            Money.ZERO,
            TODAY.withDayOfMonth(1),
            true,
            Money.ZERO,
            false,
            Money.ZERO);
    when(service.list()).thenReturn(List.of(a, b));
    when(service.get(anyLong())).thenReturn(a);
    when(service.consolidated(any())).thenReturn(new BigDecimal("1090.00"));
    when(service.form(anyLong()))
        .thenAnswer(
            i -> {
              var f = new AccountForm();
              f.setName(a.name());
              f.setInstitution(a.institution());
              f.setOpeningDate(a.openingDate());
              f.setOpeningBalance(a.openingBalance());
              return f;
            });
    when(service.statement(anyLong()))
        .thenReturn(
            List.of(
                new MovementView(
                    1L,
                    TODAY,
                    "Ajuste de teste",
                    AccountMovement.Kind.ADJUSTMENT,
                    new BigDecimal("90.00"),
                    new BigDecimal("1090.00"),
                    true)));
    when(service.transfers())
        .thenReturn(
            List.of(
                new TransferView(
                    1L,
                    a.name(),
                    b.name(),
                    new BigDecimal("10.00"),
                    TODAY,
                    "Transferência de teste",
                    false)));
    return service;
  }

  @Bean
  EntryService entryService() {
    var service = mock(EntryService.class);
    when(service.list(any(), any(), any(), any(), any()))
        .thenAnswer(
            i ->
                List.of(
                    entry(1L, i.getArgument(0), EntryStatus.PENDING),
                    entry(2L, i.getArgument(0), EntryStatus.COMPLETED),
                    entry(3L, i.getArgument(0), EntryStatus.CANCELLED)));
    when(service.get(anyLong(), any()))
        .thenAnswer(
            i ->
                entry(
                    i.getArgument(0),
                    i.getArgument(1),
                    ((Long) i.getArgument(0)) == 2L ? EntryStatus.COMPLETED : EntryStatus.PENDING));
    when(service.form(anyLong(), any()))
        .thenAnswer(
            i -> {
              var f = new EntryForm();
              f.setDescription("Lançamento de teste");
              f.setExpectedAmount(new BigDecimal("100.00"));
              f.setCategoryId(2L);
              f.setAccountId(10L);
              f.setDueDate(TODAY);
              f.setCompetence(YearMonth.from(TODAY));
              return f;
            });
    when(service.forReport(any(), any(), any()))
        .thenAnswer(
            i -> {
              YearMonth start = i.getArgument(0), end = i.getArgument(1);
              Long category = i.getArgument(2);
              return service.all().stream()
                  .filter(
                      e ->
                          !e.competence().isBefore(start.atDay(1))
                              && !e.competence().isAfter(end.atEndOfMonth())
                              && (category == null || category.equals(e.categoryId())))
                  .toList();
            });
    when(service.all())
        .thenReturn(
            List.of(
                entry(1L, EntryKind.INCOME, EntryStatus.COMPLETED),
                entry(2L, EntryKind.EXPENSE, EntryStatus.PENDING)));
    return service;
  }
}
