package br.com.descomplicado.financas.financing;

import br.com.descomplicado.financas.account.AccountService;
import br.com.descomplicado.financas.category.CategoryRepository;
import br.com.descomplicado.financas.installment.Installments;
import br.com.descomplicado.financas.shared.*;
import br.com.descomplicado.financas.transaction.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class FinancingService {
  private final FinancingRepository contracts;
  private final EntryRepository entries;
  private final EntryService entryService;
  private final CategoryRepository categories;
  private final AccountService accounts;
  private final OperationGuard operations;

  public FinancingService(
      FinancingRepository contracts,
      EntryRepository entries,
      EntryService entryService,
      CategoryRepository categories,
      AccountService accounts,
      OperationGuard operations) {
    this.contracts = contracts;
    this.entries = entries;
    this.entryService = entryService;
    this.categories = categories;
    this.accounts = accounts;
    this.operations = operations;
  }

  public record ContractView(
      Long id,
      String description,
      BigDecimal totalNominal,
      int installments,
      LocalDate firstDueDate,
      BigDecimal remainingNominal,
      BigDecimal paidActual,
      int pending,
      int cancelled) {}

  public List<EntryView> installments(Long id) {
    return entries.findByFinancingIdOrderByInstallmentNumberAsc(id).stream()
        .map(e -> entryService.get(e.getId(), EntryKind.EXPENSE))
        .toList();
  }

  private ContractView view(FinancingContract c) {
    var rows = installments(c.getId());
    var remaining = Money.ZERO;
    var paid = Money.ZERO;
    int pending = 0, cancelled = 0;
    for (var e : rows) {
      if (e.status() == EntryStatus.PENDING) {
        remaining = remaining.add(e.expectedAmount());
        pending++;
      } else if (e.status() == EntryStatus.COMPLETED) paid = paid.add(e.actualAmount());
      else cancelled++;
    }
    return new ContractView(
        c.getId(),
        c.getDescription(),
        c.getTotalNominal(),
        c.getInstallments(),
        c.getFirstDueDate(),
        remaining,
        paid,
        pending,
        cancelled);
  }

  public List<ContractView> list() {
    return contracts.findAll(Sort.by(Sort.Direction.DESC, "id")).stream().map(this::view).toList();
  }

  public ContractView get(Long id) {
    return view(
        contracts
            .findById(id)
            .orElseThrow(() -> new BusinessException("Financiamento não encontrado.")));
  }

  @Transactional
  public void create(FinancingForm f) {
    if (!operations.claim(f.getOperationId(), "create-financing")) return;
    var amounts = Installments.split(f.getTotalNominal(), f.getInstallments());
    var category =
        categories
            .lock(f.getCategoryId())
            .orElseThrow(() -> new BusinessException("Categoria não encontrada."));
    if (!category.isActive() || category.getKind() != EntryKind.EXPENSE)
      throw new BusinessException("Escolha uma categoria ativa de despesa.");
    var account = accounts.lock(f.getAccountId());
    if (!account.isActive()) throw new BusinessException("Escolha uma conta ativa.");
    var contract = contracts.saveAndFlush(new FinancingContract(f));
    for (int n = 0; n < amounts.size(); n++) {
      var month = YearMonth.from(f.getFirstDueDate()).plusMonths(n);
      var form = new EntryForm();
      var suffix = " — parcela " + (n + 1) + "/" + amounts.size();
      var description = f.getDescription().trim();
      form.setDescription(
          description.substring(0, Math.min(description.length(), 160 - suffix.length())) + suffix);
      form.setExpectedAmount(amounts.get(n));
      form.setCategoryId(category.getId());
      form.setAccountId(account.getId());
      form.setDueDate(Installments.date(month, f.getFirstDueDate().getDayOfMonth()));
      form.setCompetence(month);
      form.setPaymentMethod(PaymentMethod.BOLETO);
      var entry = new FinancialEntry(EntryKind.EXPENSE, form, category, account);
      entry.identifyFinancing(contract.getId(), n + 1);
      entries.save(entry);
    }
  }
}
