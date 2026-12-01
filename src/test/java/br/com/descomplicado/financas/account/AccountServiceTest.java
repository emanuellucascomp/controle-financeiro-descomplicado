package br.com.descomplicado.financas.account;

import static br.com.descomplicado.financas.shared.FinancialFixtures.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import br.com.descomplicado.financas.shared.*;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;

class AccountServiceTest {
  AccountRepository accounts;
  MovementRepository movements;
  TransferRepository transfers;
  OperationGuard operations;
  AccountService service;
  br.com.descomplicado.financas.reserve.ReserveMovementRepository allocations;

  @BeforeEach
  void setup() {
    accounts = mock(AccountRepository.class);
    movements = mock(MovementRepository.class);
    transfers = mock(TransferRepository.class);
    operations = mock(OperationGuard.class);
    allocations = mock(br.com.descomplicado.financas.reserve.ReserveMovementRepository.class);
    when(allocations.reservedOnAccount(anyLong(), any())).thenReturn(Money.ZERO);
    service = new AccountService(accounts, movements, transfers, operations, CLOCK, allocations);
    when(operations.claim(any(), any())).thenReturn(true);
  }

  @Test
  void balanceUsesOpeningAndOnlyRealizedMovementsUpToRequestedDate() {
    var a = account(10L, "1000.00");
    when(movements.total(10L, TODAY)).thenReturn(new BigDecimal("-125.30"));
    assertEquals(new BigDecimal("874.70"), service.balance(a, TODAY));
    verify(movements).total(10L, TODAY);
    assertEquals(Money.ZERO, service.balance(a, a.getOpeningDate().minusDays(1)));
  }

  @Test
  void consolidationIncludesInactiveAccounts() {
    var a = account(10L, "100.00");
    var b = account(20L, "300.00");
    var f = accountForm("300.00");
    f.setActive(false);
    b.update(f);
    when(accounts.findAll()).thenReturn(List.of(a, b));
    when(movements.total(anyLong(), eq(TODAY))).thenReturn(Money.ZERO);
    assertEquals(new BigDecimal("400.00"), service.consolidated(TODAY));
  }

  @Test
  void postingRejectsFutureAndDatesBeforeOpeningAndInactiveAccounts() {
    var a = account(10L, "0.00");
    assertThrows(BusinessException.class, () -> service.validatePosting(a, TODAY.plusDays(1)));
    assertThrows(
        BusinessException.class, () -> service.validatePosting(a, a.getOpeningDate().minusDays(1)));
    assertDoesNotThrow(() -> service.validatePosting(a, a.getOpeningDate()));
    var f = accountForm("0");
    f.setActive(false);
    a.update(f);
    assertThrows(BusinessException.class, () -> service.validatePosting(a, TODAY));
  }

  @Test
  void openingBalanceCannotChangeAfterHistoryEvenIfReversed() {
    var a = account(10L, "100.00");
    when(accounts.lock(10L)).thenReturn(Optional.of(a));
    when(movements.existsByAccountId(10L)).thenReturn(true);
    var f = accountForm("200.00");
    assertThrows(BusinessException.class, () -> service.save(10L, f));
    assertEquals(new BigDecimal("100.00"), a.getOpeningBalance());
  }

  @Test
  void allocationsProtectOpeningEvenAfterAllFundsAreReleasedOrReversed() {
    var a = account(10L, "1000.00");
    when(accounts.lock(10L)).thenReturn(Optional.of(a));
    when(allocations.existsByAccountId(10L)).thenReturn(true);
    var f = accountForm("900.00");
    assertThrows(BusinessException.class, () -> service.save(10L, f));
    assertEquals(new BigDecimal("1000.00"), a.getOpeningBalance());
  }

  @Test
  void accountViewDistinguishesReservedAndFreeWithoutChangingBankBalance() {
    var a = account(10L, "1000.00");
    when(accounts.findById(10L)).thenReturn(Optional.of(a));
    when(movements.total(10L, TODAY)).thenReturn(Money.ZERO);
    when(allocations.reservedOnAccount(10L, TODAY)).thenReturn(new BigDecimal("300.00"));
    var view = service.get(10L);
    assertEquals(new BigDecimal("1000.00"), view.balance());
    assertEquals(new BigDecimal("300.00"), view.reserved());
    assertEquals(new BigDecimal("700.00"), view.free());
    when(movements.total(10L, TODAY)).thenReturn(new BigDecimal("-800.00"));
    assertEquals(new BigDecimal("-100.00"), service.get(10L).free());
  }

  @Test
  void adjustmentRequiresNonzeroAmountAndUsesSignedValue() {
    var a = account(10L, "100.00");
    when(accounts.lock(10L)).thenReturn(Optional.of(a));
    var f = new AdjustmentForm();
    f.setDate(TODAY);
    f.setReason("Correção sintética");
    f.setAmount(Money.ZERO);
    assertThrows(BusinessException.class, () -> service.adjust(10L, f));
    f.setAmount(new BigDecimal("-12.34"));
    service.adjust(10L, f);
    var saved = ArgumentCaptor.forClass(AccountMovement.class);
    verify(movements).save(saved.capture());
    assertEquals(new BigDecimal("-12.34"), saved.getValue().getAmount());
    assertEquals(AccountMovement.Kind.ADJUSTMENT, saved.getValue().getKind());
  }

  private TransferForm transferForm() {
    var f = new TransferForm();
    f.setSourceId(20L);
    f.setDestinationId(10L);
    f.setAmount(new BigDecimal("50.01"));
    f.setDate(TODAY);
    return f;
  }

  @Test
  void transferLocksInIdOrderAndCreatesEqualOppositeMovements() {
    var a = account(10L, "0");
    var b = account(20L, "100");
    when(accounts.lock(10L)).thenReturn(Optional.of(a));
    when(accounts.lock(20L)).thenReturn(Optional.of(b));
    when(transfers.save(any())).thenAnswer(i -> i.getArgument(0));
    service.transfer(transferForm());
    var order = inOrder(accounts);
    order.verify(accounts).lock(10L);
    order.verify(accounts).lock(20L);
    var saved = ArgumentCaptor.forClass(AccountMovement.class);
    verify(movements, times(2)).save(saved.capture());
    assertEquals(
        Money.ZERO,
        saved.getAllValues().stream()
            .map(AccountMovement::getAmount)
            .reduce(Money.ZERO, BigDecimal::add));
    assertEquals(new BigDecimal("-50.01"), saved.getAllValues().getFirst().getAmount());
    assertTrue(
        saved.getAllValues().stream().allMatch(m -> m.getKind() == AccountMovement.Kind.TRANSFER));
  }

  @Test
  void transferToSameAccountIsRejected() {
    var f = transferForm();
    f.setDestinationId(f.getSourceId());
    assertThrows(BusinessException.class, () -> service.transfer(f));
    verifyNoInteractions(accounts, movements, transfers);
  }

  @Test
  void retriedTransferDoesNotMoveMoneyAgain() {
    when(operations.claim(any(), any())).thenReturn(false);
    service.transfer(transferForm());
    verifyNoInteractions(accounts, movements, transfers);
  }

  @Test
  void reversalOfTransferReversesBothLegsAndCannotRepeat() {
    var a = account(10L, "0");
    var b = account(20L, "100");
    var t = new AccountTransfer(b, a, transferForm());
    when(transfers.lock(1L)).thenReturn(Optional.of(t));
    when(accounts.lock(10L)).thenReturn(Optional.of(a));
    when(accounts.lock(20L)).thenReturn(Optional.of(b));
    when(movements.unreversedTransfer(1L))
        .thenReturn(
            List.of(
                new AccountMovement(
                    b,
                    new BigDecimal("-50.01"),
                    TODAY,
                    "Transferência",
                    AccountMovement.Kind.TRANSFER,
                    null,
                    t,
                    UUID.randomUUID()),
                new AccountMovement(
                    a,
                    new BigDecimal("50.01"),
                    TODAY,
                    "Transferência",
                    AccountMovement.Kind.TRANSFER,
                    null,
                    t,
                    UUID.randomUUID())));
    service.reverseTransfer(1L, UUID.randomUUID());
    assertTrue(t.isReversed());
    var saved = ArgumentCaptor.forClass(AccountMovement.class);
    verify(movements, times(2)).save(saved.capture());
    assertTrue(
        saved.getAllValues().stream()
            .allMatch(
                m -> m.getKind() == AccountMovement.Kind.REVERSAL && m.getReversalOf() != null));
    assertThrows(BusinessException.class, () -> service.reverseTransfer(1L, UUID.randomUUID()));
  }
}
