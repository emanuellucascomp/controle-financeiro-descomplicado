package br.com.descomplicado.financas.account;

import br.com.descomplicado.financas.shared.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
@Transactional(readOnly = true)
public class AccountService {
  private final AccountRepository accounts;
  private final MovementRepository movements;
  private final TransferRepository transfers;
  private final OperationGuard operations;
  private final Clock clock;
  private final br.com.descomplicado.financas.reserve.ReserveMovementRepository allocations;

  public AccountService(
      AccountRepository accounts,
      MovementRepository movements,
      TransferRepository transfers,
      OperationGuard operations,
      Clock clock,
      br.com.descomplicado.financas.reserve.ReserveMovementRepository allocations) {
    this.accounts = accounts;
    this.movements = movements;
    this.transfers = transfers;
    this.operations = operations;
    this.clock = clock;
    this.allocations = allocations;
  }

  public List<AccountView> list() {
    return accounts.findAll(Sort.by("name")).stream().map(this::view).toList();
  }

  public AccountView get(Long id) {
    return view(find(id));
  }

  private BankAccount find(Long id) {
    return accounts.findById(id).orElseThrow(() -> new BusinessException("Conta não encontrada."));
  }

  private AccountView view(BankAccount a) {
    return new AccountView(
        a.getId(),
        a.getName(),
        a.getInstitution(),
        a.getType(),
        a.getOpeningBalance(),
        a.getOpeningDate(),
        a.isActive(),
        balance(a, LocalDate.now(clock)),
        movements.existsByAccountId(a.getId()) || allocations.existsByAccountId(a.getId()),
        allocations.reservedOnAccount(a.getId(), LocalDate.now(clock)));
  }

  public AccountForm form(Long id) {
    var a = find(id);
    var f = new AccountForm();
    f.setName(a.getName());
    f.setInstitution(a.getInstitution());
    f.setType(a.getType());
    f.setOpeningBalance(a.getOpeningBalance());
    f.setOpeningDate(a.getOpeningDate());
    f.setActive(a.isActive());
    f.setVersion(a.getVersion());
    return f;
  }

  public BigDecimal balance(BankAccount account, LocalDate date) {
    if (date.isBefore(account.getOpeningDate())) return Money.ZERO;
    return Money.of(account.getOpeningBalance().add(movements.total(account.getId(), date)));
  }

  public BigDecimal consolidated(LocalDate date) {
    return accounts.findAll().stream()
        .map(a -> balance(a, date))
        .reduce(Money.ZERO, BigDecimal::add);
  }

  @Transactional(propagation = Propagation.MANDATORY)
  public BankAccount lock(Long id) {
    return accounts.lock(id).orElseThrow(() -> new BusinessException("Conta não encontrada."));
  }

  public void validatePosting(BankAccount account, LocalDate date) {
    if (!account.isActive())
      throw new BusinessException("Ative a conta antes de registrar uma movimentação.");
    if (date == null || date.isAfter(LocalDate.now(clock)))
      throw new BusinessException("A data de uma movimentação realizada não pode estar no futuro.");
    if (date.isBefore(account.getOpeningDate()))
      throw new BusinessException(
          "A data deve ser igual ou posterior à referência do saldo inicial.");
  }

  @Transactional
  public void save(Long id, AccountForm f) {
    if (!operations.claim(f.getOperationId(), "save-account:" + id)) return;
    if (f.getOpeningDate() == null || f.getOpeningDate().isAfter(LocalDate.now(clock)))
      throw new BusinessException("A referência do saldo inicial não pode estar no futuro.");
    if (id == null) {
      accounts.save(new BankAccount(f));
      return;
    }
    var a = lock(id);
    if (!Objects.equals(a.getVersion(), f.getVersion()))
      throw new BusinessException("Esta conta foi alterada em outra janela. Reabra o cadastro.");
    if ((movements.existsByAccountId(id) || allocations.existsByAccountId(id))
        && (a.getOpeningBalance().compareTo(f.getOpeningBalance()) != 0
            || !a.getOpeningDate().equals(f.getOpeningDate())))
      throw new BusinessException(
          "O saldo inicial e sua referência estão bloqueados pelo histórico. Registre um ajuste com"
              + " justificativa.");
    a.update(f);
  }

  public List<MovementView> statement(Long id) {
    var a = find(id);
    BigDecimal running = a.getOpeningBalance();
    var result = new ArrayList<MovementView>();
    for (var m : movements.findByAccountIdOrderByFinancialDateAscIdAsc(id)) {
      running = running.add(m.getAmount());
      result.add(
          new MovementView(
              m.getId(),
              m.getFinancialDate(),
              m.getDescription(),
              m.getKind(),
              m.getAmount(),
              running,
              m.getKind() == AccountMovement.Kind.ADJUSTMENT
                  && !movements.existsByReversalOfId(m.getId())));
    }
    return result;
  }

  @Transactional
  public void adjust(Long id, AdjustmentForm form) {
    if (!operations.claim(form.getOperationId(), "adjust-account:" + id)) return;
    var a = lock(id);
    validatePosting(a, form.getDate());
    var amount = Money.of(form.getAmount());
    if (amount.signum() == 0)
      throw new BusinessException("O ajuste deve ter valor diferente de zero.");
    movements.save(
        new AccountMovement(
            a,
            amount,
            form.getDate(),
            form.getReason().trim(),
            AccountMovement.Kind.ADJUSTMENT,
            null,
            null,
            form.getOperationId()));
  }

  @Transactional
  public void reverseAdjustment(Long accountId, Long movementId, UUID token) {
    if (!operations.claim(token, "reverse-adjustment:" + movementId)) return;
    lock(accountId);
    var m =
        movements
            .findById(movementId)
            .orElseThrow(() -> new BusinessException("Movimentação não encontrada."));
    if (!m.getAccount().getId().equals(accountId) || m.getKind() != AccountMovement.Kind.ADJUSTMENT)
      throw new BusinessException("Este ajuste não pertence à conta.");
    if (movements.existsByReversalOfId(movementId))
      throw new BusinessException("Este ajuste já foi estornado.");
    movements.save(m.reversal(token));
  }

  @Transactional
  public void transfer(TransferForm form) {
    if (!operations.claim(form.getOperationId(), "transfer")) return;
    if (form.getSourceId().equals(form.getDestinationId()))
      throw new BusinessException("Escolha contas de origem e destino diferentes.");
    // Ordem fixa de locks impede deadlocks em transferências simultâneas e opostas.
    var first = lock(Math.min(form.getSourceId(), form.getDestinationId()));
    var second = lock(Math.max(form.getSourceId(), form.getDestinationId()));
    var source = first.getId().equals(form.getSourceId()) ? first : second;
    var destination = first.getId().equals(form.getDestinationId()) ? first : second;
    validatePosting(source, form.getDate());
    validatePosting(destination, form.getDate());
    var t = transfers.save(new AccountTransfer(source, destination, form));
    movements.save(
        new AccountMovement(
            source,
            t.getAmount().negate(),
            t.getFinancialDate(),
            t.getDescription(),
            AccountMovement.Kind.TRANSFER,
            null,
            t,
            form.getOperationId()));
    movements.save(
        new AccountMovement(
            destination,
            t.getAmount(),
            t.getFinancialDate(),
            t.getDescription(),
            AccountMovement.Kind.TRANSFER,
            null,
            t,
            form.getOperationId()));
  }

  public List<TransferView> transfers() {
    return transfers.findAll(Sort.by(Sort.Direction.DESC, "financialDate", "id")).stream()
        .map(
            t ->
                new TransferView(
                    t.getId(),
                    t.getSource().getName(),
                    t.getDestination().getName(),
                    t.getAmount(),
                    t.getFinancialDate(),
                    t.getDescription(),
                    t.isReversed()))
        .toList();
  }

  @Transactional
  public void reverseTransfer(Long id, UUID token) {
    if (!operations.claim(token, "reverse-transfer:" + id)) return;
    var t =
        transfers
            .lock(id)
            .orElseThrow(() -> new BusinessException("Transferência não encontrada."));
    if (t.isReversed()) throw new BusinessException("Esta transferência já foi estornada.");
    lock(Math.min(t.getSource().getId(), t.getDestination().getId()));
    lock(Math.max(t.getSource().getId(), t.getDestination().getId()));
    var originals = movements.unreversedTransfer(id);
    if (originals.size() != 2)
      throw new BusinessException("O histórico da transferência está inconsistente.");
    originals.forEach(m -> movements.save(m.reversal(token)));
    t.reverse();
  }
}
