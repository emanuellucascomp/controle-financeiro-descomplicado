package br.com.descomplicado.financas.creditcard;

import static br.com.descomplicado.financas.shared.FinancialFixtures.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import br.com.descomplicado.financas.account.*;
import br.com.descomplicado.financas.category.*;
import br.com.descomplicado.financas.shared.*;
import br.com.descomplicado.financas.transaction.EntryKind;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

class CardServiceTest {
  CardRepository cards = mock(CardRepository.class);
  InvoiceRepository invoices = mock(InvoiceRepository.class);
  PurchaseRepository purchases = mock(PurchaseRepository.class);
  ChargeRepository charges = mock(ChargeRepository.class);
  CategoryRepository categories = mock(CategoryRepository.class);
  AccountService accounts = mock(AccountService.class);
  MovementRepository movements = mock(MovementRepository.class);
  OperationGuard operations = mock(OperationGuard.class);
  CardService service =
      new CardService(
          cards, invoices, purchases, charges, categories, accounts, movements, operations, CLOCK);
  CreditCard card;
  CardInvoice invoice;
  BankAccount account = account(10, "1000");
  Category category = category(EntryKind.EXPENSE);

  CardForm cardForm() {
    var f = new CardForm();
    f.setName("Cartão sintético");
    f.setCreditLimit(new BigDecimal("5000.00"));
    f.setClosingDay(20);
    f.setDueDay(28);
    return f;
  }

  PurchaseForm purchase() {
    var f = new PurchaseForm();
    f.setDescription("Compra sintética");
    f.setTotal(new BigDecimal("100.00"));
    f.setPurchaseDate(TODAY);
    f.setInstallments(3);
    f.setCategoryId(2L);
    return f;
  }

  InvoicePaymentForm payment() {
    var f = new InvoicePaymentForm();
    f.setAccountId(10L);
    f.setDate(TODAY);
    return f;
  }

  @BeforeEach
  void setup() {
    card = new CreditCard(cardForm());
    ReflectionTestUtils.setField(card, "id", 1L);
    ReflectionTestUtils.setField(card, "version", 0L);
    invoice = new CardInvoice(card, YearMonth.from(TODAY));
    ReflectionTestUtils.setField(invoice, "id", 10L);
    when(operations.claim(any(), any())).thenReturn(true);
    when(cards.lock(1L)).thenReturn(Optional.of(card));
    when(invoices.cardId(10L)).thenReturn(Optional.of(1L));
    when(invoices.lock(10L)).thenReturn(Optional.of(invoice));
    when(categories.lock(2L)).thenReturn(Optional.of(category));
    when(accounts.lock(10L)).thenReturn(account);
    when(charges.committed(1L)).thenReturn(Money.ZERO);
    when(charges.total(10L)).thenReturn(new BigDecimal("100.00"));
    when(invoices.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));
    when(purchases.saveAndFlush(any()))
        .thenAnswer(
            i -> {
              var p = (CardPurchase) i.getArgument(0);
              ReflectionTestUtils.setField(p, "id", 2L);
              return p;
            });
  }

  @Test
  void purchaseOnClosingGoesToTheNextInvoice() {
    assertEquals(YearMonth.of(2026, 12), card.invoiceMonth(LocalDate.of(2026, 12, 19)));
    assertEquals(YearMonth.of(2027, 1), card.invoiceMonth(LocalDate.of(2026, 12, 20)));
    assertEquals(YearMonth.of(2027, 1), card.invoiceMonth(LocalDate.of(2026, 12, 21)));
  }

  @Test
  void dueDateAlwaysFollowsAdjustedClosingEvenInFebruary() {
    var f = cardForm();
    f.setClosingDay(31);
    f.setDueDay(30);
    var c = new CreditCard(f);
    assertEquals(LocalDate.of(2024, 2, 29), c.closing(YearMonth.of(2024, 2)));
    assertEquals(LocalDate.of(2024, 3, 30), c.due(YearMonth.of(2024, 2)));
    assertEquals(YearMonth.of(2024, 3), c.invoiceMonth(LocalDate.of(2024, 2, 29)));
  }

  @Test
  void purchaseDistributesCentsAcrossInvoicesWithoutPostingToBank() {
    service.purchase(1L, purchase());
    var capture = ArgumentCaptor.forClass(CardCharge.class);
    verify(charges, times(3)).save(capture.capture());
    var rows = capture.getAllValues();
    assertEquals(new BigDecimal("33.34"), rows.getFirst().getAmount());
    assertEquals(new BigDecimal("33.33"), rows.getLast().getAmount());
    assertEquals(LocalDate.of(2027, 2, 1), rows.getLast().getInvoice().getMonth());
    verifyNoInteractions(movements, accounts);
  }

  @Test
  void manualAssignmentRequiresReasonAndIsRecorded() {
    var f = purchase();
    f.setFirstMonth(YearMonth.of(2027, 1));
    assertThrows(BusinessException.class, () -> service.purchase(1L, f));
    f.setAssignmentReason("Ajuste informado pela instituição");
    service.purchase(1L, f);
    var capture = ArgumentCaptor.forClass(CardPurchase.class);
    verify(purchases).saveAndFlush(capture.capture());
    assertEquals(LocalDate.of(2026, 12, 1), capture.getValue().getDefaultMonth());
    assertEquals(LocalDate.of(2027, 1, 1), capture.getValue().getFirstMonth());
    assertEquals(f.getAssignmentReason(), capture.getValue().getAssignmentReason());
  }

  @Test
  void limitInactiveCardAndFuturePurchaseAreRejected() {
    var limit = purchase();
    limit.setTotal(new BigDecimal("5000.01"));
    assertThrows(BusinessException.class, () -> service.purchase(1L, limit));
    var future = purchase();
    future.setPurchaseDate(TODAY.plusDays(1));
    assertThrows(BusinessException.class, () -> service.purchase(1L, future));
    ReflectionTestUtils.setField(card, "active", false);
    assertThrows(BusinessException.class, () -> service.purchase(1L, purchase()));
    verify(charges, never()).save(any());
  }

  @Test
  void paidInvoiceCannotReceiveNewCharges() {
    when(invoices.findByCardIdAndMonth(eq(1L), any())).thenReturn(Optional.of(invoice));
    invoice.pay(new BigDecimal("100"), TODAY);
    assertThrows(BusinessException.class, () -> service.purchase(1L, purchase()));
    verify(purchases, never()).saveAndFlush(any());
  }

  @Test
  void paymentPostsExactlyTheInvoiceTotalAndDoesNotCreateConsumption() {
    var f = payment();
    service.pay(10L, f);
    assertTrue(invoice.isPaid());
    assertEquals(new BigDecimal("100.00"), invoice.getPaidAmount());
    var capture = ArgumentCaptor.forClass(AccountMovement.class);
    verify(movements).save(capture.capture());
    assertEquals(AccountMovement.Kind.INVOICE, capture.getValue().getKind());
    assertEquals(new BigDecimal("-100.00"), capture.getValue().getAmount());
    var order = inOrder(cards, invoices, accounts, movements);
    order.verify(cards).lock(1L);
    order.verify(invoices).lock(10L);
    order.verify(accounts).lock(10L);
    order.verify(movements).save(any());
    verify(charges, never()).save(any());
    assertThrows(BusinessException.class, () -> service.pay(10L, payment()));
  }

  @Test
  void reversalPreservesDateAndAllowsInactiveCardAndAccount() {
    invoice.pay(new BigDecimal("100"), TODAY.minusDays(2));
    ReflectionTestUtils.setField(card, "active", false);
    ReflectionTestUtils.setField(account, "active", false);
    var original =
        AccountMovement.invoicePayment(
            account, invoice, new BigDecimal("100"), TODAY.minusDays(2), UUID.randomUUID());
    when(movements.unreversedInvoice(10L)).thenReturn(List.of(original));
    service.reverse(10L, UUID.randomUUID());
    assertFalse(invoice.isPaid());
    var capture = ArgumentCaptor.forClass(AccountMovement.class);
    verify(movements).save(capture.capture());
    assertSame(original, capture.getValue().getReversalOf());
    assertEquals(TODAY.minusDays(2), capture.getValue().getFinancialDate());
    assertEquals(new BigDecimal("100.00"), capture.getValue().getAmount());
    verify(accounts, never()).validatePosting(any(), any());
  }

  @Test
  void cancellationPreservesPurchaseAndRejectsPaidInvoices() {
    var p = new CardPurchase(card, purchase(), category, YearMonth.from(TODAY));
    when(purchases.lock(2L)).thenReturn(Optional.of(p));
    when(charges.findByPurchaseIdOrderByPositionAsc(2L))
        .thenReturn(List.of(new CardCharge(p, invoice, 1, new BigDecimal("100.00"))));
    var f = new CancellationForm();
    f.setReason("Compra lançada incorretamente");
    invoice.pay(new BigDecimal("100"), TODAY);
    assertThrows(BusinessException.class, () -> service.cancelPurchase(1L, 2L, f));
    invoice.reopen();
    service.cancelPurchase(1L, 2L, f);
    assertTrue(p.isCancelled());
    assertEquals(f.getReason(), p.getCancellationReason());
    verify(purchases, never()).delete(any(CardPurchase.class));
  }

  @Test
  void usedCardCyclesAndStaleVersionsAreProtected() {
    when(invoices.existsByCardId(1L)).thenReturn(true);
    var f = cardForm();
    f.setClosingDay(21);
    assertThrows(BusinessException.class, () -> service.save(1L, f));
    f.setClosingDay(20);
    f.setVersion(4L);
    assertThrows(BusinessException.class, () -> service.save(1L, f));
  }

  @Test
  void operationRetryDoesNotRepeatAnyFinancialEffects() {
    when(operations.claim(any(), any())).thenReturn(false);
    service.purchase(1L, purchase());
    service.pay(10L, payment());
    service.reverse(10L, UUID.randomUUID());
    verifyNoInteractions(cards, invoices, purchases, charges, accounts, movements, categories);
  }

  @Test
  void cancelledPurchasesAreExcludedFromConsumption() {
    var p = new CardPurchase(card, purchase(), category, YearMonth.from(TODAY));
    var charge = new CardCharge(p, invoice, 1, new BigDecimal("33.34"));
    when(charges.findAll()).thenReturn(List.of(charge));
    assertEquals(
        new BigDecimal("33.34"), service.consumption(YearMonth.from(TODAY)).getFirst().amount());
    invoice.pay(new BigDecimal("33.34"), TODAY);
    assertEquals(
        new BigDecimal("33.34"), service.consumption(YearMonth.from(TODAY)).getFirst().amount());
    p.cancel("Correção");
    assertTrue(service.consumption(YearMonth.from(TODAY)).isEmpty());
  }
}
