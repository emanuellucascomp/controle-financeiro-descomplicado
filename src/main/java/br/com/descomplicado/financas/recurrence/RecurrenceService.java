package br.com.descomplicado.financas.recurrence;

import br.com.descomplicado.financas.account.*;
import br.com.descomplicado.financas.category.*;
import br.com.descomplicado.financas.shared.*;
import br.com.descomplicado.financas.transaction.*;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class RecurrenceService {
  private final RecurrenceRepository rules;
  private final EntryRepository entries;
  private final CategoryRepository categories;
  private final AccountService accounts;
  private final OperationGuard operations;
  private final Clock clock;

  public RecurrenceService(
      RecurrenceRepository rules,
      EntryRepository entries,
      CategoryRepository categories,
      AccountService accounts,
      OperationGuard operations,
      Clock clock) {
    this.rules = rules;
    this.entries = entries;
    this.categories = categories;
    this.accounts = accounts;
    this.operations = operations;
    this.clock = clock;
  }

  public record RuleView(
      Long id,
      String description,
      EntryKind kind,
      java.math.BigDecimal amount,
      String category,
      String account,
      LocalDate startMonth,
      LocalDate endMonth,
      int intervalMonths,
      int dueDay,
      boolean active,
      boolean eligible) {}

  public List<RuleView> list() {
    return rules.findAllByOrderByIdAsc().stream()
        .map(
            r ->
                new RuleView(
                    r.getId(),
                    r.getDescription(),
                    r.getKind(),
                    r.getAmount(),
                    r.getCategory().getName(),
                    r.getAccount().getName(),
                    r.getStartMonth(),
                    r.getEndMonth(),
                    r.getIntervalMonths(),
                    r.getDueDay(),
                    r.isActive(),
                    r.getCategory().isActive() && r.getAccount().isActive()))
        .toList();
  }

  public RecurrenceForm form(Long id) {
    return rules
        .findById(id)
        .orElseThrow(() -> new BusinessException("Recorrência não encontrada."))
        .form();
  }

  @Transactional
  public void save(Long id, RecurrenceForm f) {
    if (!operations.claim(f.getOperationId(), "save-recurrence:" + id)) return;
    var now = YearMonth.now(clock);
    if (f.getStartMonth().isBefore(now.minusYears(10))
        || f.getStartMonth().isAfter(now.plusYears(10)))
      throw new BusinessException("O início deve estar a até dez anos do mês atual.");
    if (f.getEndMonth() != null && f.getEndMonth().isBefore(f.getStartMonth()))
      throw new BusinessException("O fim não pode ser anterior ao início.");
    RecurrenceRule r = id == null ? null : locked(id);
    if (r != null) {
      if (!r.isActive()) throw new BusinessException("Esta recorrência está encerrada.");
      if (!Objects.equals(r.getVersion(), f.getVersion()))
        throw new BusinessException("Recorrência alterada em outra janela. Reabra o cadastro.");
      if (r.getKind() != f.getKind()
          || !YearMonth.from(r.getStartMonth()).equals(f.getStartMonth())
          || r.getIntervalMonths() != f.getIntervalMonths())
        throw new BusinessException(
            "Tipo, início e intervalo são fixos. Encerre esta regra e crie outra para mudar a"
                + " frequência.");
    }
    var c =
        categories
            .lock(f.getCategoryId())
            .orElseThrow(() -> new BusinessException("Categoria não encontrada."));
    if (!c.isActive() || c.getKind() != f.getKind())
      throw new BusinessException("Escolha uma categoria ativa do tipo correto.");
    var a = accounts.lock(f.getAccountId());
    if (!a.isActive()) throw new BusinessException("Escolha uma conta ativa.");
    if (r == null) r = rules.saveAndFlush(new RecurrenceRule(f, c, a));
    else r.update(f, c, a);
    generate(r, now.plusMonths(11));
  }

  private RecurrenceRule locked(Long id) {
    return rules.lock(id).orElseThrow(() -> new BusinessException("Recorrência não encontrada."));
  }

  @Transactional
  public void stop(Long id, UUID operationId) {
    if (!operations.claim(operationId, "stop-recurrence:" + id)) return;
    locked(id).stop();
  }

  @Transactional
  public int generate(Long id, UUID operationId) {
    if (!operations.claim(operationId, "generate-recurrence:" + id)) return 0;
    return generate(locked(id), YearMonth.now(clock).plusMonths(11));
  }

  @Transactional
  public int recover(Long id) {
    return generate(locked(id), YearMonth.now(clock).plusMonths(11));
  }

  private int generate(RecurrenceRule r, YearMonth horizon) {
    if (!r.isActive()) return 0;
    var c =
        categories
            .lock(r.getCategory().getId())
            .orElseThrow(() -> new BusinessException("Categoria não encontrada."));
    var a = accounts.lock(r.getAccount().getId());
    if (!c.isActive() || !a.isActive())
      throw new BusinessException(
          "Geração suspensa: reative a conta e a categoria ou edite a recorrência.");
    int count = 0;
    for (var month = YearMonth.from(r.getStartMonth());
        !month.isAfter(horizon);
        month = month.plusMonths(r.getIntervalMonths())) {
      if (!r.occurs(month)) break;
      if (entries.existsByRecurrenceIdAndRecurrenceMonth(r.getId(), month.atDay(1))) continue;
      var entry = new FinancialEntry(r.getKind(), r.occurrence(month), c, a);
      entry.identifyOccurrence(r.getId(), month.atDay(1));
      entries.save(entry);
      count++;
    }
    return count;
  }
}
