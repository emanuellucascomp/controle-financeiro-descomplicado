package br.com.descomplicado.financas.reserve;

import br.com.descomplicado.financas.account.*;
import br.com.descomplicado.financas.shared.*;
import java.math.*;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class ReserveService {
  private final ReserveRepository reserves;
  private final ReserveMovementRepository ledger;
  private final AccountService accounts;
  private final MovementRepository movements;
  private final OperationGuard operations;
  private final Clock clock;

  public ReserveService(
      ReserveRepository reserves,
      ReserveMovementRepository ledger,
      AccountService accounts,
      MovementRepository movements,
      OperationGuard operations,
      Clock clock) {
    this.reserves = reserves;
    this.ledger = ledger;
    this.accounts = accounts;
    this.movements = movements;
    this.operations = operations;
    this.clock = clock;
  }

  public record GoalView(
      Long id,
      String name,
      Long accountId,
      String account,
      boolean accountActive,
      BigDecimal targetAmount,
      LocalDate targetDate,
      String notes,
      boolean active,
      BigDecimal reserved,
      BigDecimal remaining,
      BigDecimal progress,
      BigDecimal netYield,
      boolean overdue,
      boolean hasHistory,
      Long version) {}

  public record LedgerView(
      Long id,
      LocalDate date,
      ReserveMovement.Kind kind,
      String description,
      BigDecimal amount,
      BigDecimal balance,
      Long sourceMovementId,
      Long reversalOf,
      boolean reversible) {}

  public record YieldCandidate(Long id, String description, BigDecimal amount, LocalDate date) {}

  private ReserveGoal find(Long id) {
    return reserves
        .findById(id)
        .orElseThrow(() -> new BusinessException("Reserva não encontrada."));
  }

  private ReserveGoal lock(Long id) {
    return reserves.lock(id).orElseThrow(() -> new BusinessException("Reserva não encontrada."));
  }

  private GoalView view(ReserveGoal r) {
    var today = LocalDate.now(clock);
    var amount = ledger.balance(r.getId(), today);
    var history = ledger.findByReserveIdOrderByFinancialDateAscIdAsc(r.getId());
    var netYield = Money.ZERO;
    for (var m : history)
      if (m.getKind() == ReserveMovement.Kind.YIELD
          || (m.getReversalOf() != null
              && m.getReversalOf().getKind() == ReserveMovement.Kind.YIELD))
        netYield = netYield.add(m.getAmount());
    return new GoalView(
        r.getId(),
        r.getName(),
        r.getAccount().getId(),
        r.getAccount().getName(),
        r.getAccount().isActive(),
        r.getTargetAmount(),
        r.getTargetDate(),
        r.getNotes(),
        r.isActive(),
        amount,
        r.getTargetAmount().subtract(amount).max(Money.ZERO),
        amount.multiply(new BigDecimal("100")).divide(r.getTargetAmount(), 2, RoundingMode.HALF_UP),
        netYield,
        r.getTargetDate() != null
            && r.getTargetDate().isBefore(today)
            && amount.compareTo(r.getTargetAmount()) < 0,
        !history.isEmpty(),
        r.getVersion());
  }

  public List<GoalView> list() {
    return reserves.findAllByOrderByNameAscIdAsc().stream().map(this::view).toList();
  }

  public GoalView get(Long id) {
    return view(find(id));
  }

  public ReserveForm form(Long id) {
    return find(id).form();
  }

  public ReservePosition position(LocalDate date) {
    var bank = accounts.consolidated(date);
    var reserved = ledger.total(date);
    return new ReservePosition(date, bank, reserved, bank.subtract(reserved));
  }

  public List<LedgerView> history(Long id) {
    var rows = ledger.findByReserveIdOrderByFinancialDateAscIdAsc(id);
    var reversed = new HashSet<Long>();
    for (var m : rows) if (m.getReversalOf() != null) reversed.add(m.getReversalOf().getId());
    var daily = new TreeMap<LocalDate, BigDecimal>();
    for (var m : rows) daily.merge(m.getFinancialDate(), m.getAmount(), BigDecimal::add);
    var closings = new HashMap<LocalDate, BigDecimal>();
    var running = Money.ZERO;
    for (var day : daily.entrySet()) {
      running = running.add(day.getValue());
      closings.put(day.getKey(), running);
    }
    var result = new ArrayList<LedgerView>();
    for (var m : rows) {
      result.add(
          new LedgerView(
              m.getId(),
              m.getFinancialDate(),
              m.getKind(),
              m.getDescription(),
              m.getAmount(),
              closings.get(m.getFinancialDate()),
              m.getSourceMovement() == null ? null : m.getSourceMovement().getId(),
              m.getReversalOf() == null ? null : m.getReversalOf().getId(),
              m.getReversalOf() == null && !reversed.contains(m.getId())));
    }
    return result;
  }

  public List<YieldCandidate> yields(Long id) {
    var r = find(id);
    return movements.eligibleReserveYields(r.getAccount().getId()).stream()
        .filter(m -> !m.getFinancialDate().isAfter(LocalDate.now(clock)))
        .map(
            m ->
                new YieldCandidate(
                    m.getId(), m.getDescription(), m.getAmount(), m.getFinancialDate()))
        .toList();
  }

  @Transactional
  public void save(Long id, ReserveForm f) {
    if (!operations.claim(f.getOperationId(), "save-reserve:" + id)) return;
    var existing = id == null ? null : lock(id);
    if (existing != null) {
      if (!Objects.equals(existing.getVersion(), f.getVersion()))
        throw new BusinessException("Reserva alterada em outra janela. Reabra o cadastro.");
      if (!existing.getAccount().getId().equals(f.getAccountId()) && ledger.existsByReserveId(id))
        throw new BusinessException(
            "A conta fica protegida após a primeira alocação, mesmo estornada. Libere o valor e"
                + " crie outra reserva para mudar de conta.");
    }
    var account = accounts.lock(f.getAccountId());
    if (!account.isActive()
        && (existing == null || !existing.getAccount().getId().equals(account.getId())))
      throw new BusinessException("Escolha uma conta ativa.");
    if (reserves.duplicate(f.getName(), f.getAccountId(), id))
      throw new BusinessException("Já existe uma reserva com este nome na conta.");
    if (existing == null) reserves.save(new ReserveGoal(f, account));
    else existing.update(f, account);
  }

  private void requireVersion(ReserveGoal r, Long version) {
    if (!Objects.equals(r.getVersion(), version))
      throw new BusinessException(
          "Esta meta foi alterada em outra janela. Reabra o formulário da reserva.");
  }

  private void requireActive(ReserveGoal r, BankAccount account) {
    if (!r.isActive() || !account.isActive())
      throw new BusinessException("Ative a reserva e a conta antes de alocar valores.");
  }

  private void requireFree(BankAccount account, BigDecimal amount) {
    var today = LocalDate.now(clock);
    var free =
        accounts.balance(account, today).subtract(ledger.reservedOnAccount(account.getId(), today));
    if (free.compareTo(amount) < 0)
      throw new BusinessException(
          "Saldo livre insuficiente nesta conta. Libere outra alocação ou confira o saldo bancário"
              + " antes de reservar mais.");
  }

  @Transactional
  public void allocate(Long id, AllocationForm f) {
    if (!operations.claim(f.getOperationId(), "allocate-reserve:" + id)) return;
    var r = lock(id);
    requireVersion(r, f.getVersion());
    var a = accounts.lock(r.getAccount().getId());
    requireActive(r, a);
    var amount = Money.positive(f.getAmount());
    requireFree(a, amount);
    ledger.save(
        new ReserveMovement(
            r,
            amount,
            ReserveMovement.Kind.ALLOCATE,
            LocalDate.now(clock),
            f.getDescription(),
            null,
            f.getOperationId()));
  }

  @Transactional
  public void release(Long id, AllocationForm f) {
    if (!operations.claim(f.getOperationId(), "release-reserve:" + id)) return;
    var r = lock(id);
    requireVersion(r, f.getVersion());
    accounts.lock(r.getAccount().getId());
    var amount = Money.positive(f.getAmount());
    if (ledger.balance(id, LocalDate.now(clock)).compareTo(amount) < 0)
      throw new BusinessException("O valor supera o saldo reservado nesta meta.");
    ledger.save(
        new ReserveMovement(
            r,
            amount.negate(),
            ReserveMovement.Kind.RELEASE,
            LocalDate.now(clock),
            f.getDescription(),
            null,
            f.getOperationId()));
  }

  @Transactional
  public void linkYield(Long id, YieldForm f) {
    if (!operations.claim(f.getOperationId(), "yield-reserve:" + id)) return;
    var r = lock(id);
    requireVersion(r, f.getVersion());
    var a = accounts.lock(r.getAccount().getId());
    requireActive(r, a);
    var source =
        movements
            .eligibleReserveYield(f.getSourceMovementId(), a.getId())
            .orElseThrow(
                () ->
                    new BusinessException(
                        "Selecione um recebimento desta conta, realizado e ainda não vinculado a"
                            + " rendimento de reserva."));
    if (source.getFinancialDate().isAfter(LocalDate.now(clock)))
      throw new BusinessException("O recebimento não pode estar no futuro.");
    var amount = Money.positive(source.getAmount());
    requireFree(a, amount);
    ledger.save(
        new ReserveMovement(
            r,
            amount,
            ReserveMovement.Kind.YIELD,
            LocalDate.now(clock),
            f.getDescription(),
            source,
            f.getOperationId()));
  }

  @Transactional
  public void reverse(Long id, Long movementId, ReserveReversalForm f) {
    if (!operations.claim(f.getOperationId(), "reverse-reserve:" + id + ":" + movementId)) return;
    var r = lock(id);
    var a = accounts.lock(r.getAccount().getId());
    var original =
        ledger
            .findById(movementId)
            .orElseThrow(() -> new BusinessException("Alocação não encontrada."));
    if (!original.getReserve().getId().equals(id) || original.getReversalOf() != null)
      throw new BusinessException("Escolha um registro original desta reserva.");
    if (ledger.existsByReversalOfId(movementId))
      throw new BusinessException("Este registro já foi estornado.");
    if (original.getAmount().signum() < 0) requireFree(a, original.getAmount().negate());
    var daily = new TreeMap<LocalDate, BigDecimal>();
    for (var m : ledger.findByReserveIdOrderByFinancialDateAscIdAsc(id))
      daily.merge(m.getFinancialDate(), m.getAmount(), BigDecimal::add);
    daily.merge(original.getFinancialDate(), original.getAmount().negate(), BigDecimal::add);
    var balance = Money.ZERO;
    for (var amount : daily.values()) {
      balance = balance.add(amount);
      if (balance.signum() < 0)
        throw new BusinessException(
            "O estorno deixaria saldo reservado negativo no histórico. Corrija primeiro as"
                + " liberações que dependem desta alocação.");
    }
    ledger.save(original.reversal(f.getDescription(), f.getOperationId()));
  }
}
