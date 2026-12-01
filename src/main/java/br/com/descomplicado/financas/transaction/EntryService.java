package br.com.descomplicado.financas.transaction;

import br.com.descomplicado.financas.account.*;
import br.com.descomplicado.financas.category.*;
import br.com.descomplicado.financas.shared.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class EntryService {
  private final EntryRepository entries;
  private final CategoryRepository categories;
  private final AccountService accounts;
  private final MovementRepository movements;
  private final OperationGuard operations;
  private final Clock clock;

  public EntryService(
      EntryRepository entries,
      CategoryRepository categories,
      AccountService accounts,
      MovementRepository movements,
      OperationGuard operations,
      Clock clock) {
    this.entries = entries;
    this.categories = categories;
    this.accounts = accounts;
    this.movements = movements;
    this.operations = operations;
    this.clock = clock;
  }

  public List<EntryView> list(
      EntryKind kind, YearMonth month, Long categoryId, Long accountId, EntryStatus status) {
    Specification<FinancialEntry> spec = (root, q, cb) -> cb.equal(root.get("kind"), kind);
    if (month != null) spec = spec.and((r, q, cb) -> cb.equal(r.get("competence"), month.atDay(1)));
    if (categoryId != null)
      spec = spec.and((r, q, cb) -> cb.equal(r.get("category").get("id"), categoryId));
    if (accountId != null)
      spec = spec.and((r, q, cb) -> cb.equal(r.get("account").get("id"), accountId));
    if (status != null) spec = spec.and((r, q, cb) -> cb.equal(r.get("status"), status));
    return views(entries.findAll(spec, Sort.by("dueDate", "id")));
  }

  public List<EntryView> forReport(YearMonth start, YearMonth end, Long categoryId) {
    Specification<FinancialEntry> spec =
        (r, q, cb) -> cb.between(r.get("competence"), start.atDay(1), end.atDay(1));
    if (categoryId != null)
      spec = spec.and((r, q, cb) -> cb.equal(r.get("category").get("id"), categoryId));
    return views(entries.findAll(spec, Sort.by("competence", "dueDate", "id")));
  }

  public List<EntryView> all() {
    return views(entries.findAll());
  }

  public EntryView get(Long id, EntryKind kind) {
    return view(find(id, kind));
  }

  private FinancialEntry find(Long id, EntryKind kind) {
    var e =
        entries.findById(id).orElseThrow(() -> new BusinessException("Lançamento não encontrado."));
    checkKind(e, kind);
    return e;
  }

  private void checkKind(FinancialEntry e, EntryKind kind) {
    if (e.getKind() != kind)
      throw new BusinessException("O lançamento não pertence a esta página.");
  }

  private List<EntryView> views(List<FinancialEntry> records) {
    if (records.isEmpty()) return List.of();
    var history =
        movements.entryIdsWithHistory(records.stream().map(FinancialEntry::getId).toList());
    return records.stream().map(entry -> view(entry, history.contains(entry.getId()))).toList();
  }

  private EntryView view(FinancialEntry entry) {
    return view(entry, movements.existsByEntryId(entry.getId()));
  }

  private EntryView view(FinancialEntry e, boolean hasHistory) {
    return new EntryView(
        e.getId(),
        e.getKind(),
        e.getDescription(),
        e.getExpectedAmount(),
        e.getActualAmount(),
        e.getCategory().getId(),
        e.getCategory().getName(),
        e.getAccount().getId(),
        e.getAccount().getName(),
        e.getDueDate(),
        e.getActualDate(),
        e.getCompetence(),
        e.getPaymentMethod(),
        e.getResponsible(),
        e.getNotes(),
        e.getStatus(),
        e.getStatus() == EntryStatus.PENDING && e.getDueDate().isBefore(LocalDate.now(clock)),
        hasHistory,
        e.getRecurrenceId() != null || e.getFinancingId() != null);
  }

  public EntryForm form(Long id, EntryKind kind) {
    var e = find(id, kind);
    if (e.getStatus() != EntryStatus.PENDING)
      throw new BusinessException(
          "Somente lançamentos pendentes podem ser editados. Estorne um realizado antes de"
              + " corrigir.");
    var f = new EntryForm();
    f.setDescription(e.getDescription());
    f.setExpectedAmount(e.getExpectedAmount());
    f.setCategoryId(e.getCategory().getId());
    f.setAccountId(e.getAccount().getId());
    f.setDueDate(e.getDueDate());
    f.setCompetence(YearMonth.from(e.getCompetence()));
    f.setPaymentMethod(e.getPaymentMethod());
    f.setResponsible(e.getResponsible());
    f.setNotes(e.getNotes());
    f.setVersion(e.getVersion());
    return f;
  }

  @Transactional
  public void save(Long id, EntryKind kind, EntryForm form) {
    if (!operations.claim(form.getOperationId(), "save-entry:" + kind + ":" + id)) return;
    FinancialEntry existing = null;
    if (id != null) {
      existing =
          entries.lock(id).orElseThrow(() -> new BusinessException("Lançamento não encontrado."));
      checkKind(existing, kind);
      if (existing.getStatus() != EntryStatus.PENDING)
        throw new BusinessException("Somente lançamentos pendentes podem ser editados.");
      if (!Objects.equals(existing.getVersion(), form.getVersion()))
        throw new BusinessException(
            "Este lançamento foi alterado em outra janela. Reabra o cadastro.");
    }
    var c =
        categories
            .lock(form.getCategoryId())
            .orElseThrow(() -> new BusinessException("Categoria não encontrada."));
    if (c.getKind() != kind || !c.isActive())
      throw new BusinessException("Escolha uma categoria ativa do tipo correto.");
    var a = accounts.lock(form.getAccountId());
    if (!a.isActive()) throw new BusinessException("Escolha uma conta ativa.");
    if (existing == null) entries.save(new FinancialEntry(kind, form, c, a));
    else existing.update(form, c, a);
  }

  @Transactional
  public void settle(Long id, EntryKind kind, SettlementForm form) {
    if (!operations.claim(form.getOperationId(), "settle-entry:" + id)) return;
    var e = entries.lock(id).orElseThrow(() -> new BusinessException("Lançamento não encontrado."));
    checkKind(e, kind);
    if (e.getStatus() != EntryStatus.PENDING)
      throw new BusinessException("Este lançamento já foi realizado ou cancelado.");
    var account = accounts.lock(e.getAccount().getId());
    accounts.validatePosting(account, form.getDate());
    e.settle(form.getAmount(), form.getDate());
    BigDecimal signed =
        kind == EntryKind.INCOME ? e.getActualAmount() : e.getActualAmount().negate();
    movements.save(
        new AccountMovement(
            account,
            signed,
            form.getDate(),
            e.getDescription(),
            kind == EntryKind.INCOME ? AccountMovement.Kind.INCOME : AccountMovement.Kind.EXPENSE,
            e,
            null,
            form.getOperationId()));
  }

  @Transactional
  public void reverse(Long id, EntryKind kind, UUID token) {
    if (!operations.claim(token, "reverse-entry:" + id)) return;
    var e = entries.lock(id).orElseThrow(() -> new BusinessException("Lançamento não encontrado."));
    checkKind(e, kind);
    if (e.getStatus() != EntryStatus.COMPLETED)
      throw new BusinessException("Somente lançamentos realizados podem ser estornados.");
    accounts.lock(e.getAccount().getId());
    var originals = movements.unreversedEntry(id);
    if (originals.size() != 1)
      throw new BusinessException("O histórico deste lançamento está inconsistente.");
    if (movements.hasActiveReserveYield(originals.getFirst().getId()))
      throw new BusinessException(
          "Este recebimento está vinculado a um rendimento de reserva. Estorne primeiro a"
              + " vinculação na reserva e depois corrija a receita.");
    movements.save(originals.getFirst().reversal(token));
    e.reopen();
  }

  @Transactional
  public void cancel(Long id, EntryKind kind, UUID token) {
    if (!operations.claim(token, "cancel-entry:" + id)) return;
    var e = entries.lock(id).orElseThrow(() -> new BusinessException("Lançamento não encontrado."));
    checkKind(e, kind);
    if (e.getStatus() != EntryStatus.PENDING)
      throw new BusinessException("Somente lançamentos pendentes podem ser cancelados.");
    e.cancel();
  }

  @Transactional
  public void delete(Long id, EntryKind kind, UUID token) {
    if (!operations.claim(token, "delete-entry:" + id)) return;
    var e = entries.lock(id).orElseThrow(() -> new BusinessException("Lançamento não encontrado."));
    checkKind(e, kind);
    if (e.getFinancingId() != null)
      throw new BusinessException(
          "Esta parcela pertence a um financiamento. Cancele para preservar o contrato e o"
              + " histórico.");
    if (e.getRecurrenceId() != null)
      throw new BusinessException(
          "Esta previsão pertence a uma recorrência. Cancele para preservar a identidade da"
              + " ocorrência.");
    if (e.getStatus() == EntryStatus.COMPLETED || movements.existsByEntryId(id))
      throw new BusinessException(
          "Há histórico financeiro. Preserve o registro: estorne e cancele o lançamento.");
    entries.delete(e);
  }
}
