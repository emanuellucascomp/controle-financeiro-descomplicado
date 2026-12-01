package br.com.descomplicado.financas;

import static org.junit.jupiter.api.Assertions.*;

import br.com.descomplicado.financas.shared.InstallationMetadataRepository;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class FoundationPostgresIT {
  @Container
  static final PostgreSQLContainer<?> POSTGRES =
      new PostgreSQLContainer<>("postgres:17.7-bookworm");

  @DynamicPropertySource
  static void database(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", POSTGRES::getUsername);
    registry.add("spring.datasource.password", POSTGRES::getPassword);
  }

  @Autowired InstallationMetadataRepository repository;
  @Autowired Flyway flyway;
  @Autowired JdbcTemplate jdbc;
  @Autowired br.com.descomplicado.financas.account.AccountService accounts;
  @Autowired br.com.descomplicado.financas.transaction.EntryService entries;
  @Autowired br.com.descomplicado.financas.category.CategoryService categories;
  @Autowired br.com.descomplicado.financas.account.AccountRepository accountRepository;
  @Autowired br.com.descomplicado.financas.account.MovementRepository movementRepository;
  @Autowired br.com.descomplicado.financas.transaction.EntryRepository entryRepository;
  @Autowired br.com.descomplicado.financas.dashboard.DashboardService dashboard;
  @Autowired java.time.Clock clock;

  @Autowired br.com.descomplicado.financas.recurrence.RecurrenceService recurrences;
  @Autowired br.com.descomplicado.financas.recurrence.RecurrenceRepository recurrenceRepository;

  @Test
  void recurringGenerationIsConcurrentSafeAndPreservesCancelledAndEditedEntries() throws Exception {
    var account = createAccount("1000.00");
    var month = java.time.YearMonth.now(clock);
    var f = new br.com.descomplicado.financas.recurrence.RecurrenceForm();
    f.setDescription("Recorrência IT " + java.util.UUID.randomUUID());
    f.setAccountId(account);
    f.setCategoryId(
        categories.list().stream()
            .filter(c -> c.kind() == f.getKind() && c.active())
            .findFirst()
            .orElseThrow()
            .id());
    f.setAmount(new java.math.BigDecimal("123.45"));
    f.setStartMonth(month.minusMonths(2));
    f.setDueDay(31);
    long movementsBefore = movementRepository.count();
    recurrences.save(null, f);
    recurrences.save(null, f);
    var id =
        recurrences.list().stream()
            .filter(r -> r.description().equals(f.getDescription()))
            .findFirst()
            .orElseThrow()
            .id();
    assertEquals(
        14,
        jdbc.queryForObject(
            "select count(*) from financial_entry where recurrence_id=?", Integer.class, id));
    var first = entries.list(f.getKind(), month, null, account, null).getFirst();
    entries.cancel(first.id(), f.getKind(), java.util.UUID.randomUUID());
    var edit = recurrences.form(id);
    edit.setAmount(new java.math.BigDecimal("234.56"));
    recurrences.save(id, edit);
    assertEquals(
        new java.math.BigDecimal("123.45"), entries.get(first.id(), f.getKind()).expectedAmount());
    jdbc.update(
        "delete from financial_entry where recurrence_id=? and recurrence_month=?",
        id,
        month.plusMonths(1).atDay(1));
    try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
      var latch = new java.util.concurrent.CountDownLatch(1);
      java.util.concurrent.Callable<Integer> task =
          () -> {
            latch.await();
            return recurrences.recover(id);
          };
      var a = pool.submit(task);
      var b = pool.submit(task);
      latch.countDown();
      assertEquals(
          1,
          a.get(20, java.util.concurrent.TimeUnit.SECONDS)
              + b.get(20, java.util.concurrent.TimeUnit.SECONDS));
    }
    assertEquals(
        14,
        jdbc.queryForObject(
            "select count(*) from financial_entry where recurrence_id=?", Integer.class, id));
    assertEquals(
        br.com.descomplicado.financas.transaction.EntryStatus.CANCELLED,
        entries.get(first.id(), f.getKind()).status());
    assertEquals(
        new java.math.BigDecimal("234.56"),
        entries
            .list(f.getKind(), month.plusMonths(1), null, account, null)
            .getFirst()
            .expectedAmount());
    assertEquals(new java.math.BigDecimal("1000.00"), accounts.get(account).balance());
    assertEquals(movementsBefore, movementRepository.count());
    assertThrows(
        br.com.descomplicado.financas.shared.BusinessException.class,
        () -> entries.delete(first.id(), f.getKind(), java.util.UUID.randomUUID()));
    assertThrows(
        org.springframework.dao.DataIntegrityViolationException.class,
        () ->
            jdbc.update(
                "insert into"
                    + " financial_entry(kind,description,expected_amount,category_id,account_id,due_date,competence,payment_method,recurrence_id,recurrence_month)"
                    + " select"
                    + " kind,description,expected_amount,category_id,account_id,due_date,competence,payment_method,recurrence_id,recurrence_month"
                    + " from financial_entry where id=?",
                first.id()));
  }

  @Autowired br.com.descomplicado.financas.creditcard.CardService cardService;
  @Autowired br.com.descomplicado.financas.financing.FinancingService financingService;

  private Long createCard() {
    var f = new br.com.descomplicado.financas.creditcard.CardForm();
    f.setName("Cartão IT " + java.util.UUID.randomUUID());
    f.setCreditLimit(new java.math.BigDecimal("5000.00"));
    f.setClosingDay(31);
    f.setDueDay(5);
    cardService.save(null, f);
    return cardService.list().stream()
        .filter(c -> c.name().equals(f.getName()))
        .findFirst()
        .orElseThrow()
        .id();
  }

  private br.com.descomplicado.financas.creditcard.PurchaseForm cardPurchase() {
    var f = new br.com.descomplicado.financas.creditcard.PurchaseForm();
    f.setDescription("Compra IT " + java.util.UUID.randomUUID());
    f.setTotal(new java.math.BigDecimal("100.00"));
    f.setInstallments(3);
    f.setPurchaseDate(java.time.LocalDate.now(clock));
    f.setCategoryId(
        categories.list().stream()
            .filter(
                c ->
                    c.active()
                        && c.kind() == br.com.descomplicado.financas.transaction.EntryKind.EXPENSE)
            .findFirst()
            .orElseThrow()
            .id());
    return f;
  }

  @Test
  void invoiceConcurrentPaymentsReversalAndCancellationPreserveCashAndConsumption()
      throws Exception {
    var account = createAccount("1000.00");
    var card = createCard();
    var purchase = cardPurchase();
    cardService.purchase(card, purchase);
    cardService.purchase(card, purchase);
    var rows =
        cardService.invoices().stream()
            .filter(i -> i.cardId().equals(card))
            .sorted(
                java.util.Comparator.comparing(
                    br.com.descomplicado.financas.creditcard.CardService.InvoiceView::month))
            .toList();
    assertEquals(3, rows.size());
    assertEquals(
        new java.math.BigDecimal("100.00"),
        rows.stream()
            .map(br.com.descomplicado.financas.creditcard.CardService.InvoiceView::total)
            .reduce(new java.math.BigDecimal("0.00"), java.math.BigDecimal::add));
    var invoice = rows.getFirst();
    assertEquals(new java.math.BigDecimal("33.34"), invoice.total());
    var horizon = java.time.YearMonth.from(invoice.dueDate());
    var projection = dashboard.summary(horizon).projection();
    var consumption =
        dashboard.summary(java.time.YearMonth.from(invoice.month())).cardConsumption();
    var latch = new java.util.concurrent.CountDownLatch(1);
    try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
      java.util.concurrent.Callable<Boolean> task =
          () -> {
            latch.await();
            var f = new br.com.descomplicado.financas.creditcard.InvoicePaymentForm();
            f.setAccountId(account);
            f.setDate(java.time.LocalDate.now(clock));
            try {
              cardService.pay(invoice.id(), f);
              return true;
            } catch (br.com.descomplicado.financas.shared.BusinessException e) {
              return false;
            }
          };
      var a = pool.submit(task);
      var b = pool.submit(task);
      latch.countDown();
      assertNotEquals(
          a.get(20, java.util.concurrent.TimeUnit.SECONDS),
          b.get(20, java.util.concurrent.TimeUnit.SECONDS));
    }
    assertEquals(new java.math.BigDecimal("966.66"), accounts.get(account).balance());
    assertEquals(1, movementRepository.findByAccountIdOrderByFinancialDateAscIdAsc(account).size());
    assertEquals(projection, dashboard.summary(horizon).projection());
    assertEquals(
        consumption,
        dashboard.summary(java.time.YearMonth.from(invoice.month())).cardConsumption());
    var cancellation = new br.com.descomplicado.financas.creditcard.CancellationForm();
    cancellation.setReason("Correção sintética");
    var purchaseId = cardService.purchases(card).getFirst().id();
    assertThrows(
        br.com.descomplicado.financas.shared.BusinessException.class,
        () -> cardService.cancelPurchase(card, purchaseId, cancellation));
    var token = java.util.UUID.randomUUID();
    cardService.reverse(invoice.id(), token);
    cardService.reverse(invoice.id(), token);
    assertEquals(new java.math.BigDecimal("1000.00"), accounts.get(account).balance());
    assertEquals(2, movementRepository.findByAccountIdOrderByFinancialDateAscIdAsc(account).size());
    var paidAgain = new br.com.descomplicado.financas.creditcard.InvoicePaymentForm();
    paidAgain.setAccountId(account);
    paidAgain.setDate(java.time.LocalDate.now(clock));
    cardService.pay(invoice.id(), paidAgain);
    cardService.pay(invoice.id(), paidAgain);
    assertEquals(new java.math.BigDecimal("966.66"), accounts.get(account).balance());
    cardService.reverse(invoice.id(), java.util.UUID.randomUUID());
    cardService.cancelPurchase(card, purchaseId, cancellation);
    assertTrue(cardService.purchases(card).getFirst().cancelled());
    assertEquals(new java.math.BigDecimal("0.00"), cardService.get(card).committed());
    assertEquals(3, cardService.invoices().stream().filter(i -> i.cardId().equals(card)).count());
  }

  @Test
  void failedInvoicePaymentRollsBackItsKeyAndLeavesTheInvoiceOpen() {
    var account = createAccount("1000.00");
    var card = createCard();
    cardService.purchase(card, cardPurchase());
    var invoice =
        cardService.invoices().stream()
            .filter(i -> i.cardId().equals(card))
            .findFirst()
            .orElseThrow();
    var f = new br.com.descomplicado.financas.creditcard.InvoicePaymentForm();
    f.setAccountId(account);
    f.setDate(java.time.LocalDate.now(clock).plusDays(1));
    assertThrows(
        br.com.descomplicado.financas.shared.BusinessException.class,
        () -> cardService.pay(invoice.id(), f));
    assertFalse(cardService.invoice(invoice.id()).paid());
    f.setDate(java.time.LocalDate.now(clock));
    cardService.pay(invoice.id(), f);
    assertTrue(cardService.invoice(invoice.id()).paid());
  }

  @Test
  void financingUsesExistingSettlementAndReversalRulesWithoutDuplicatingItsInstallments() {
    var account = createAccount("1000.00");
    var f = new br.com.descomplicado.financas.financing.FinancingForm();
    f.setDescription("Contrato IT " + java.util.UUID.randomUUID());
    f.setTotalNominal(new java.math.BigDecimal("100.00"));
    f.setInstallments(3);
    f.setFirstDueDate(java.time.LocalDate.now(clock));
    f.setAccountId(account);
    f.setCategoryId(cardPurchase().getCategoryId());
    financingService.create(f);
    financingService.create(f);
    var contract =
        financingService.list().stream()
            .filter(c -> c.description().equals(f.getDescription()))
            .findFirst()
            .orElseThrow();
    var rows = financingService.installments(contract.id());
    assertEquals(3, rows.size());
    assertEquals(f.getTotalNominal(), contract.remainingNominal());
    var entry = rows.getFirst();
    var payment = new br.com.descomplicado.financas.transaction.SettlementForm();
    payment.setAmount(new java.math.BigDecimal("30.00"));
    payment.setDate(java.time.LocalDate.now(clock));
    entries.settle(entry.id(), entry.kind(), payment);
    assertEquals(
        new java.math.BigDecimal("66.66"), financingService.get(contract.id()).remainingNominal());
    assertEquals(new java.math.BigDecimal("970.00"), accounts.get(account).balance());
    entries.reverse(entry.id(), entry.kind(), java.util.UUID.randomUUID());
    assertEquals(f.getTotalNominal(), financingService.get(contract.id()).remainingNominal());
    assertThrows(
        br.com.descomplicado.financas.shared.BusinessException.class,
        () -> entries.delete(entry.id(), entry.kind(), java.util.UUID.randomUUID()));
  }

  @Test
  void cardConstraintsRejectIncompletePaymentMissingReasonsAndCrossCardCharges() {
    var card = createCard();
    cardService.purchase(card, cardPurchase());
    var invoice =
        cardService.invoices().stream()
            .filter(i -> i.cardId().equals(card))
            .findFirst()
            .orElseThrow();
    var purchase = cardService.purchases(card).getFirst();
    var other = createCard();
    assertThrows(
        org.springframework.dao.DataIntegrityViolationException.class,
        () ->
            jdbc.update("update card_invoice set paid_date=CURRENT_DATE where id=?", invoice.id()));
    assertThrows(
        org.springframework.dao.DataIntegrityViolationException.class,
        () ->
            jdbc.update(
                "update card_purchase set first_month=first_month+interval '1"
                    + " month',assignment_reason=null where id=?",
                purchase.id()));
    assertThrows(
        org.springframework.dao.DataIntegrityViolationException.class,
        () ->
            jdbc.update(
                "update card_charge set card_id=? where purchase_id=?", other, purchase.id()));
  }

  @Autowired br.com.descomplicado.financas.reserve.ReserveService reserveService;
  @Autowired br.com.descomplicado.financas.reserve.ReserveMovementRepository reserveLedger;

  private Long createReserve(Long account) {
    var f = new br.com.descomplicado.financas.reserve.ReserveForm();
    f.setName("Reserva IT " + java.util.UUID.randomUUID());
    f.setAccountId(account);
    f.setTargetAmount(new java.math.BigDecimal("1000.00"));
    reserveService.save(null, f);
    return reserveService.list().stream()
        .filter(r -> r.name().equals(f.getName()))
        .findFirst()
        .orElseThrow()
        .id();
  }

  private br.com.descomplicado.financas.reserve.AllocationForm allocation(String amount) {
    var f = new br.com.descomplicado.financas.reserve.AllocationForm();
    f.setAmount(new java.math.BigDecimal(amount));
    f.setDescription("Alocação sintética IT");
    return f;
  }

  @Test
  void concurrentGoalsCannotAllocateTheSameFreeMoneyTwiceAndNeverChangeTheBankLedger()
      throws Exception {
    var account = createAccount("1000.00");
    var a = createReserve(account);
    var b = createReserve(account);
    var latch = new java.util.concurrent.CountDownLatch(1);
    try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
      java.util.concurrent.Callable<Boolean> first =
          () -> {
            latch.await();
            try {
              reserveService.allocate(a, allocation("600.00"));
              return true;
            } catch (br.com.descomplicado.financas.shared.BusinessException e) {
              return false;
            }
          };
      java.util.concurrent.Callable<Boolean> second =
          () -> {
            latch.await();
            try {
              reserveService.allocate(b, allocation("600.00"));
              return true;
            } catch (br.com.descomplicado.financas.shared.BusinessException e) {
              return false;
            }
          };
      var fa = pool.submit(first);
      var fb = pool.submit(second);
      latch.countDown();
      assertNotEquals(
          fa.get(20, java.util.concurrent.TimeUnit.SECONDS),
          fb.get(20, java.util.concurrent.TimeUnit.SECONDS));
    }
    assertEquals(new java.math.BigDecimal("1000.00"), accounts.get(account).balance());
    assertEquals(new java.math.BigDecimal("600.00"), accounts.get(account).reserved());
    assertEquals(new java.math.BigDecimal("400.00"), accounts.get(account).free());
    assertEquals(0, movementRepository.findByAccountIdOrderByFinancialDateAscIdAsc(account).size());
    assertTrue(accounts.get(account).openingLocked());
    var opening = accounts.form(account);
    opening.setOpeningBalance(new java.math.BigDecimal("900.00"));
    assertThrows(
        br.com.descomplicado.financas.shared.BusinessException.class,
        () -> accounts.save(account, opening));
    var token = allocation("100.00");
    reserveService.allocate(a, token);
    reserveService.allocate(a, token);
    assertEquals(new java.math.BigDecimal("700.00"), accounts.get(account).reserved());
    var reserveForm = reserveService.form(a);
    reserveForm.setActive(false);
    reserveService.save(a, reserveForm);
    assertEquals(new java.math.BigDecimal("700.00"), accounts.get(account).reserved());
  }

  @Test
  void yieldReceiptCanOnlyBeLinkedOnceAcrossGoalsAndMustBeUnlinkedBeforeBankReversal()
      throws Exception {
    var account = createAccount("1000.00");
    var a = createReserve(account);
    var b = createReserve(account);
    var kind = br.com.descomplicado.financas.transaction.EntryKind.INCOME;
    var entry = createEntry(account, kind);
    var payment = new br.com.descomplicado.financas.transaction.SettlementForm();
    payment.setAmount(new java.math.BigDecimal("10.10"));
    payment.setDate(java.time.LocalDate.now(clock));
    entries.settle(entry, kind, payment);
    var source = movementRepository.unreversedEntry(entry).getFirst().getId();
    var latch = new java.util.concurrent.CountDownLatch(1);
    try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
      java.util.concurrent.Callable<Boolean> first =
          () -> {
            latch.await();
            var f = new br.com.descomplicado.financas.reserve.YieldForm();
            f.setSourceMovementId(source);
            f.setDescription("Rendimento IT");
            try {
              reserveService.linkYield(a, f);
              return true;
            } catch (br.com.descomplicado.financas.shared.BusinessException e) {
              return false;
            }
          };
      java.util.concurrent.Callable<Boolean> second =
          () -> {
            latch.await();
            var f = new br.com.descomplicado.financas.reserve.YieldForm();
            f.setSourceMovementId(source);
            f.setDescription("Rendimento IT");
            try {
              reserveService.linkYield(b, f);
              return true;
            } catch (br.com.descomplicado.financas.shared.BusinessException e) {
              return false;
            }
          };
      var fa = pool.submit(first);
      var fb = pool.submit(second);
      latch.countDown();
      assertNotEquals(
          fa.get(20, java.util.concurrent.TimeUnit.SECONDS),
          fb.get(20, java.util.concurrent.TimeUnit.SECONDS));
    }
    assertEquals(new java.math.BigDecimal("1010.10"), accounts.get(account).balance());
    assertEquals(new java.math.BigDecimal("10.10"), accounts.get(account).reserved());
    assertEquals(new java.math.BigDecimal("1000.00"), accounts.get(account).free());
    assertEquals(1, movementRepository.findByAccountIdOrderByFinancialDateAscIdAsc(account).size());
    var reverseKey = java.util.UUID.randomUUID();
    assertThrows(
        br.com.descomplicado.financas.shared.BusinessException.class,
        () -> entries.reverse(entry, kind, reverseKey));
    var goal = reserveService.get(a).reserved().signum() > 0 ? a : b;
    var allocation = reserveService.history(goal).getFirst();
    var correction = new br.com.descomplicado.financas.reserve.ReserveReversalForm();
    correction.setDescription("Correção do vínculo");
    reserveService.reverse(goal, allocation.id(), correction);
    reserveService.reverse(goal, allocation.id(), correction);
    assertEquals(new java.math.BigDecimal("0.00"), accounts.get(account).reserved());
    assertEquals(new java.math.BigDecimal("1010.10"), accounts.get(account).balance());
    var relink = new br.com.descomplicado.financas.reserve.YieldForm();
    relink.setSourceMovementId(source);
    relink.setDescription("Não deve duplicar");
    assertThrows(
        br.com.descomplicado.financas.shared.BusinessException.class,
        () -> reserveService.linkYield(goal, relink));
    entries.reverse(entry, kind, reverseKey);
    assertEquals(new java.math.BigDecimal("1000.00"), accounts.get(account).balance());
    assertEquals(2, movementRepository.findByAccountIdOrderByFinancialDateAscIdAsc(account).size());
    assertEquals(new java.math.BigDecimal("0.00"), reserveService.get(goal).netYield());
  }

  @Test
  void allocationFailureRollsBackItsKeyAndReleaseCorrectionRestoresReservedFundsWithoutCash() {
    var account = createAccount("1000.00");
    var reserve = createReserve(account);
    var f = allocation("1000.01");
    assertThrows(
        br.com.descomplicado.financas.shared.BusinessException.class,
        () -> reserveService.allocate(reserve, f));
    f.setAmount(new java.math.BigDecimal("100.00"));
    reserveService.allocate(reserve, f);
    reserveService.release(reserve, allocation("30.00"));
    assertEquals(new java.math.BigDecimal("70.00"), reserveService.get(reserve).reserved());
    var release =
        reserveService.history(reserve).stream()
            .filter(
                m -> m.kind() == br.com.descomplicado.financas.reserve.ReserveMovement.Kind.RELEASE)
            .findFirst()
            .orElseThrow();
    var correction = new br.com.descomplicado.financas.reserve.ReserveReversalForm();
    correction.setDescription("Estorno da liberação");
    reserveService.reverse(reserve, release.id(), correction);
    assertEquals(new java.math.BigDecimal("100.00"), reserveService.get(reserve).reserved());
    assertEquals(3, reserveService.history(reserve).size());
    assertEquals(new java.math.BigDecimal("1000.00"), accounts.get(account).balance());
    assertEquals(0, movementRepository.findByAccountIdOrderByFinancialDateAscIdAsc(account).size());
  }

  @Test
  void reserveConstraintsRejectCrossAccountLinksDuplicateSourcesAndInvalidAmounts() {
    var account = createAccount("1000.00");
    var other = createAccount("1000.00");
    var goal = createReserve(account);
    var goal2 = createReserve(account);
    var kind = br.com.descomplicado.financas.transaction.EntryKind.INCOME;
    var entry = createEntry(account, kind);
    var payment = new br.com.descomplicado.financas.transaction.SettlementForm();
    payment.setAmount(new java.math.BigDecimal("10.10"));
    payment.setDate(java.time.LocalDate.now(clock));
    entries.settle(entry, kind, payment);
    var source = movementRepository.unreversedEntry(entry).getFirst().getId();
    var link = new br.com.descomplicado.financas.reserve.YieldForm();
    link.setSourceMovementId(source);
    link.setDescription("Rendimento IT");
    reserveService.linkYield(goal, link);
    var operation = java.util.UUID.randomUUID();
    jdbc.update(
        "insert into financial_operation(id,action) values (?,?)",
        operation,
        "reserve-constraint-test");
    assertThrows(
        org.springframework.dao.DataIntegrityViolationException.class,
        () ->
            jdbc.update(
                "insert into"
                    + " reserve_movement(reserve_id,account_id,amount,kind,financial_date,description,source_movement_id,source_kind,operation_id)"
                    + " values (?,?,10.10,'YIELD',CURRENT_DATE,'Duplicado',?,'INCOME',?)",
                goal2,
                account,
                source,
                operation));
    assertThrows(
        org.springframework.dao.DataIntegrityViolationException.class,
        () -> jdbc.update("update reserve_goal set account_id=? where id=?", other, goal));
    assertThrows(
        org.springframework.dao.DataIntegrityViolationException.class,
        () ->
            jdbc.update(
                "insert into"
                    + " reserve_movement(reserve_id,account_id,amount,kind,financial_date,description,operation_id)"
                    + " values (?,?,-1,'ALLOCATE',CURRENT_DATE,'Inválido',?)",
                goal2,
                account,
                operation));
    assertThrows(
        org.springframework.dao.DataIntegrityViolationException.class,
        () ->
            jdbc.update(
                "insert into"
                    + " reserve_movement(reserve_id,account_id,amount,kind,financial_date,description,operation_id)"
                    + " values (?,?,1,'ALLOCATE',CURRENT_DATE,'Conta divergente',?)",
                goal2,
                other,
                operation));
  }

  @Autowired br.com.descomplicado.financas.report.ReportService reports;
  @Autowired br.com.descomplicado.financas.report.CsvReportExporter reportCsv;

  @Test
  void reportsReconcileRealPostgresAndExportWithoutWritingOrDuplicatingConsumption() {
    var a = createAccount("1000.00");
    var b = createAccount("0.00");
    var month = java.time.YearMonth.now(clock);
    var expenseCategory = new br.com.descomplicado.financas.category.CategoryForm();
    expenseCategory.setName("Relatório despesas " + java.util.UUID.randomUUID());
    expenseCategory.setKind(br.com.descomplicado.financas.transaction.EntryKind.EXPENSE);
    categories.save(null, expenseCategory);
    var categoryId =
        categories.list().stream()
            .filter(c -> c.name().equals(expenseCategory.getName()))
            .findFirst()
            .orElseThrow()
            .id();
    var incomeKind = br.com.descomplicado.financas.transaction.EntryKind.INCOME;
    var expenseKind = br.com.descomplicado.financas.transaction.EntryKind.EXPENSE;
    var income = createEntry(a, incomeKind);
    var expense = createEntry(a, expenseKind);
    var edit = entries.form(expense, expenseKind);
    edit.setCategoryId(categoryId);
    entries.save(expense, expenseKind, edit);
    var settle = new br.com.descomplicado.financas.transaction.SettlementForm();
    settle.setAmount(new java.math.BigDecimal("210.00"));
    settle.setDate(java.time.LocalDate.now(clock));
    entries.settle(income, incomeKind, settle);
    settle.setOperationId(java.util.UUID.randomUUID());
    settle.setAmount(new java.math.BigDecimal("90.00"));
    entries.settle(expense, expenseKind, settle);
    var transfer = new br.com.descomplicado.financas.account.TransferForm();
    transfer.setSourceId(a);
    transfer.setDestinationId(b);
    transfer.setAmount(new java.math.BigDecimal("50.00"));
    transfer.setDate(java.time.LocalDate.now(clock));
    transfer.setDescription("Transferência sintética de relatório");
    accounts.transfer(transfer);
    var reserve = createReserve(a);
    reserveService.allocate(reserve, allocation("200.00"));
    var card = createCard();
    var purchase = cardPurchase();
    purchase.setCategoryId(categoryId);
    purchase.setFirstMonth(month);
    purchase.setAssignmentReason("Competência conferida para o relatório");
    cardService.purchase(card, purchase);
    var invoice =
        cardService.invoices().stream()
            .filter(i -> i.cardId().equals(card) && i.month().equals(month.atDay(1)))
            .findFirst()
            .orElseThrow();
    var payment = new br.com.descomplicado.financas.creditcard.InvoicePaymentForm();
    payment.setAccountId(a);
    payment.setDate(java.time.LocalDate.now(clock));
    cardService.pay(invoice.id(), payment);
    long entriesBefore = entryRepository.count(),
        movementsBefore = movementRepository.count(),
        allocationsBefore = reserveLedger.count();
    var operationsBefore =
        jdbc.queryForObject("select count(*) from financial_operation", Long.class);
    var filter = new br.com.descomplicado.financas.report.ReportFilter();
    filter.setFromMonth(month);
    filter.setToMonth(month);
    filter.setCategoryId(categoryId);
    filter.setAccountId(a);
    var report = reports.build(filter);
    assertEquals(new java.math.BigDecimal("123.34"), report.totals().consumption());
    assertEquals(new java.math.BigDecimal("33.34"), report.totals().cardConsumption());
    assertEquals(new java.math.BigDecimal("0.00"), report.totals().incomeActual());
    assertEquals(new java.math.BigDecimal("210.00"), report.cash().income());
    assertEquals(new java.math.BigDecimal("1000.00"), report.cash().openingAdditions());
    assertEquals(new java.math.BigDecimal("90.00"), report.cash().directExpenses());
    assertEquals(new java.math.BigDecimal("33.34"), report.cash().invoices());
    assertEquals(new java.math.BigDecimal("-50.00"), report.cash().transfers());
    assertEquals(new java.math.BigDecimal("1036.66"), report.cash().closing());
    assertEquals(new java.math.BigDecimal("836.66"), report.cash().free());
    assertEquals(new java.math.BigDecimal("0.00"), report.cash().reconciliationDifference());
    for (var type : java.util.List.of("competencia", "caixa", "mensal"))
      assertTrue(reportCsv.export(report, type).length > 100);
    filter.setAccountId(b);
    var other = reports.build(filter);
    assertEquals(report.totals().consumption(), other.totals().consumption());
    assertEquals(new java.math.BigDecimal("50.00"), other.cash().closing());
    assertEquals(new java.math.BigDecimal("50.00"), other.cash().transfers());
    assertEquals(new java.math.BigDecimal("0.00"), other.cash().reconciliationDifference());
    assertEquals(entriesBefore, entryRepository.count());
    assertEquals(movementsBefore, movementRepository.count());
    assertEquals(allocationsBefore, reserveLedger.count());
    assertEquals(
        operationsBefore,
        jdbc.queryForObject("select count(*) from financial_operation", Long.class));
  }

  private Long createAccount(String opening) {
    var form = new br.com.descomplicado.financas.account.AccountForm();
    form.setName("Conta sintética " + java.util.UUID.randomUUID());
    form.setInstitution("Teste isolado");
    form.setOpeningBalance(new java.math.BigDecimal(opening));
    form.setOpeningDate(java.time.LocalDate.now(clock).withDayOfMonth(1));
    accounts.save(null, form);
    return accounts.list().stream()
        .filter(a -> a.name().equals(form.getName()))
        .findFirst()
        .orElseThrow()
        .id();
  }

  private Long createEntry(
      Long accountId, br.com.descomplicado.financas.transaction.EntryKind kind) {
    var form = new br.com.descomplicado.financas.transaction.EntryForm();
    form.setDescription("Lançamento sintético " + java.util.UUID.randomUUID());
    form.setExpectedAmount(new java.math.BigDecimal("100.00"));
    form.setAccountId(accountId);
    form.setCategoryId(
        categories.list().stream()
            .filter(c -> c.kind() == kind && c.active())
            .findFirst()
            .orElseThrow()
            .id());
    form.setDueDate(java.time.LocalDate.now(clock));
    form.setCompetence(java.time.YearMonth.now(clock));
    entries.save(null, kind, form);
    return entries.list(kind, form.getCompetence(), null, accountId, null).stream()
        .filter(e -> e.description().equals(form.getDescription()))
        .findFirst()
        .orElseThrow()
        .id();
  }

  @Test
  @org.springframework.transaction.annotation.Transactional
  void settlementRetryReversalAndResettlementPreserveTheLedger() {
    var id = createAccount("1000.00");
    var kind = br.com.descomplicado.financas.transaction.EntryKind.EXPENSE;
    var entry = createEntry(id, kind);
    var form = new br.com.descomplicado.financas.transaction.SettlementForm();
    form.setAmount(new java.math.BigDecimal("87.65"));
    form.setDate(java.time.LocalDate.now(clock));
    entries.settle(entry, kind, form);
    entries.settle(entry, kind, form);
    assertEquals(new java.math.BigDecimal("912.35"), accounts.get(id).balance());
    assertEquals(1, movementRepository.findByAccountIdOrderByFinancialDateAscIdAsc(id).size());
    entries.reverse(entry, kind, java.util.UUID.randomUUID());
    assertEquals(new java.math.BigDecimal("1000.00"), accounts.get(id).balance());
    form.setOperationId(java.util.UUID.randomUUID());
    entries.settle(entry, kind, form);
    assertEquals(new java.math.BigDecimal("912.35"), accounts.get(id).balance());
    assertEquals(3, movementRepository.findByAccountIdOrderByFinancialDateAscIdAsc(id).size());
  }

  @Test
  @org.springframework.transaction.annotation.Transactional
  void transferAndItsReversalNeverBecomeConsumptionAndAreIdempotent() {
    var source = createAccount("1000.00");
    var destination = createAccount("200.00");
    long entriesBefore = entryRepository.count();
    var form = new br.com.descomplicado.financas.account.TransferForm();
    form.setSourceId(source);
    form.setDestinationId(destination);
    form.setAmount(new java.math.BigDecimal("123.45"));
    form.setDate(java.time.LocalDate.now(clock));
    form.setDescription("Transferência sintética " + java.util.UUID.randomUUID());
    accounts.transfer(form);
    accounts.transfer(form);
    assertEquals(new java.math.BigDecimal("876.55"), accounts.get(source).balance());
    assertEquals(new java.math.BigDecimal("323.45"), accounts.get(destination).balance());
    assertEquals(entriesBefore, entryRepository.count());
    Long transferId =
        accounts.transfers().stream()
            .filter(t -> t.description().equals(form.getDescription()))
            .findFirst()
            .orElseThrow()
            .id();
    var token = java.util.UUID.randomUUID();
    accounts.reverseTransfer(transferId, token);
    accounts.reverseTransfer(transferId, token);
    assertEquals(new java.math.BigDecimal("1000.00"), accounts.get(source).balance());
    assertEquals(new java.math.BigDecimal("200.00"), accounts.get(destination).balance());
  }

  @Test
  void concurrentRetriesOfTheSameSettlementProduceOneMovement() throws Exception {
    Long account = createAccount("500.00");
    var kind = br.com.descomplicado.financas.transaction.EntryKind.INCOME;
    Long entry = createEntry(account, kind);
    var form = new br.com.descomplicado.financas.transaction.SettlementForm();
    form.setAmount(new java.math.BigDecimal("75.00"));
    form.setDate(java.time.LocalDate.now(clock));
    var latch = new java.util.concurrent.CountDownLatch(1);
    try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
      java.util.concurrent.Callable<Void> task =
          () -> {
            latch.await();
            entries.settle(entry, kind, form);
            return null;
          };
      var first = pool.submit(task);
      var second = pool.submit(task);
      latch.countDown();
      first.get(20, java.util.concurrent.TimeUnit.SECONDS);
      second.get(20, java.util.concurrent.TimeUnit.SECONDS);
    }
    assertEquals(new java.math.BigDecimal("575.00"), accounts.get(account).balance());
    assertEquals(1, movementRepository.findByAccountIdOrderByFinancialDateAscIdAsc(account).size());
  }

  @Test
  void failureOfTransferRollsBackTheClaimSoTheSameTokenCanBeCorrected() {
    var source = createAccount("100.00");
    var destination = createAccount("0.00");
    var form = new br.com.descomplicado.financas.account.TransferForm();
    form.setSourceId(source);
    form.setDestinationId(destination);
    form.setAmount(new java.math.BigDecimal("10.00"));
    form.setDate(java.time.LocalDate.now(clock).minusMonths(1));
    assertThrows(
        br.com.descomplicado.financas.shared.BusinessException.class,
        () -> accounts.transfer(form));
    form.setDate(java.time.LocalDate.now(clock));
    accounts.transfer(form);
    assertEquals(new java.math.BigDecimal("90.00"), accounts.get(source).balance());
  }

  @Test
  void migrationAndHibernateValidationUseAnIsolatedPostgres() {
    assertTrue(repository.findById(1L).isPresent());
    assertEquals(1L, repository.count());
    assertTrue(flyway.validateWithResult().validationSuccessful);
    assertEquals(0, flyway.migrate().migrationsExecuted);
    assertEquals(
        5,
        jdbc.queryForObject(
            "select count(*) from flyway_schema_history where success", Integer.class));
    assertThrows(
        org.springframework.dao.DataIntegrityViolationException.class,
        () ->
            jdbc.update(
                "insert into installation_metadata (id, schema_label) values (2, 'invalid')"));
  }
}
