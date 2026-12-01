package br.com.descomplicado.financas.creditcard;

import br.com.descomplicado.financas.account.*;
import br.com.descomplicado.financas.category.*;
import br.com.descomplicado.financas.installment.Installments;
import br.com.descomplicado.financas.shared.*;
import br.com.descomplicado.financas.transaction.EntryKind;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class CardService {
  private final CardRepository cards;
  private final InvoiceRepository invoices;
  private final PurchaseRepository purchases;
  private final ChargeRepository charges;
  private final CategoryRepository categories;
  private final AccountService accounts;
  private final MovementRepository movements;
  private final OperationGuard operations;
  private final Clock clock;

  public CardService(
      CardRepository cards,
      InvoiceRepository invoices,
      PurchaseRepository purchases,
      ChargeRepository charges,
      CategoryRepository categories,
      AccountService accounts,
      MovementRepository movements,
      OperationGuard operations,
      Clock clock) {
    this.cards = cards;
    this.invoices = invoices;
    this.purchases = purchases;
    this.charges = charges;
    this.categories = categories;
    this.accounts = accounts;
    this.movements = movements;
    this.operations = operations;
    this.clock = clock;
  }

  public record CardView(
      Long id,
      String name,
      BigDecimal creditLimit,
      int closingDay,
      int dueDay,
      boolean active,
      BigDecimal committed,
      BigDecimal available) {}

  public record InvoiceView(
      Long id,
      Long cardId,
      String card,
      LocalDate month,
      LocalDate closingDate,
      LocalDate dueDate,
      BigDecimal total,
      boolean paid,
      BigDecimal paidAmount,
      LocalDate paidDate) {}

  public record PurchaseView(
      Long id,
      String description,
      String category,
      BigDecimal total,
      LocalDate date,
      int installments,
      LocalDate defaultMonth,
      LocalDate firstMonth,
      String assignmentReason,
      boolean cancelled,
      String cancellationReason) {}

  public record ChargeView(
      Long purchaseId,
      String description,
      String category,
      int position,
      int installments,
      BigDecimal amount,
      boolean cancelled) {}

  public record Consumption(String category, BigDecimal amount) {}

  private CreditCard find(Long id) {
    return cards.findById(id).orElseThrow(() -> new BusinessException("Cartão não encontrado."));
  }

  private CreditCard lockCard(Long id) {
    return cards.lock(id).orElseThrow(() -> new BusinessException("Cartão não encontrado."));
  }

  private CardInvoice findInvoice(Long id) {
    return invoices.findById(id).orElseThrow(() -> new BusinessException("Fatura não encontrada."));
  }

  private CardInvoice lockInvoice(Long id) {
    return invoices.lock(id).orElseThrow(() -> new BusinessException("Fatura não encontrada."));
  }

  private CardView view(CreditCard c) {
    var committed = charges.committed(c.getId());
    return new CardView(
        c.getId(),
        c.getName(),
        c.getCreditLimit(),
        c.getClosingDay(),
        c.getDueDay(),
        c.isActive(),
        committed,
        c.getCreditLimit().subtract(committed));
  }

  private InvoiceView view(CardInvoice i) {
    return new InvoiceView(
        i.getId(),
        i.getCard().getId(),
        i.getCard().getName(),
        i.getMonth(),
        i.getClosingDate(),
        i.getDueDate(),
        charges.total(i.getId()),
        i.isPaid(),
        i.getPaidAmount(),
        i.getPaidDate());
  }

  public List<CardView> list() {
    return cards.findAll(Sort.by("name")).stream().map(this::view).toList();
  }

  public CardView get(Long id) {
    return view(find(id));
  }

  public CardForm form(Long id) {
    return find(id).form();
  }

  public List<InvoiceView> invoices() {
    return invoices.findAllByOrderByMonthDescIdDesc().stream().map(this::view).toList();
  }

  public InvoiceView invoice(Long id) {
    return view(findInvoice(id));
  }

  public List<ChargeView> invoiceCharges(Long id) {
    return charges.findByInvoiceIdOrderByPositionAscIdAsc(id).stream()
        .map(
            c ->
                new ChargeView(
                    c.getPurchase().getId(),
                    c.getPurchase().getDescription(),
                    c.getPurchase().getCategory().getName(),
                    c.getPosition(),
                    c.getPurchase().getInstallments(),
                    c.getAmount(),
                    c.getPurchase().isCancelled()))
        .toList();
  }

  public List<PurchaseView> purchases(Long cardId) {
    return purchases.findByCardIdOrderByPurchaseDateDescIdDesc(cardId).stream()
        .map(
            p ->
                new PurchaseView(
                    p.getId(),
                    p.getDescription(),
                    p.getCategory().getName(),
                    p.getTotal(),
                    p.getPurchaseDate(),
                    p.getInstallments(),
                    p.getDefaultMonth(),
                    p.getFirstMonth(),
                    p.getAssignmentReason(),
                    p.isCancelled(),
                    p.getCancellationReason()))
        .toList();
  }

  public List<Consumption> consumption(YearMonth month) {
    var totals = new TreeMap<String, BigDecimal>();
    for (var charge : charges.findAll())
      if (!charge.getPurchase().isCancelled()
          && charge.getInvoice().getMonth().equals(month.atDay(1)))
        totals.merge(
            charge.getPurchase().getCategory().getName(), charge.getAmount(), BigDecimal::add);
    return totals.entrySet().stream().map(e -> new Consumption(e.getKey(), e.getValue())).toList();
  }

  public BigDecimal pendingCash(LocalDate start, LocalDate end) {
    return invoices().stream()
        .filter(
            i ->
                !i.paid()
                    && !i.dueDate().isAfter(end)
                    && (start == null || !i.dueDate().isBefore(start)))
        .map(InvoiceView::total)
        .reduce(Money.ZERO, BigDecimal::add);
  }

  @Transactional
  public void save(Long id, CardForm f) {
    if (!operations.claim(f.getOperationId(), "save-card:" + id)) return;
    if (id == null) {
      cards.save(new CreditCard(f));
      return;
    }
    var c = lockCard(id);
    if (!Objects.equals(c.getVersion(), f.getVersion()))
      throw new BusinessException("Cartão alterado em outra janela. Reabra o cadastro.");
    if (invoices.existsByCardId(id)
        && (c.getClosingDay() != f.getClosingDay() || c.getDueDay() != f.getDueDay()))
      throw new BusinessException(
          "Há faturas vinculadas. Fechamento e vencimento ficam protegidos; cadastre outro cartão"
              + " para um novo ciclo.");
    c.update(f);
  }

  @Transactional
  public void purchase(Long cardId, PurchaseForm f) {
    if (!operations.claim(f.getOperationId(), "purchase-card:" + cardId)) return;
    var c = lockCard(cardId);
    if (!c.isActive()) throw new BusinessException("Ative o cartão antes de registrar compras.");
    if (f.getPurchaseDate().isAfter(LocalDate.now(clock)))
      throw new BusinessException("A data da compra não pode estar no futuro.");
    var category =
        categories
            .lock(f.getCategoryId())
            .orElseThrow(() -> new BusinessException("Categoria não encontrada."));
    if (!category.isActive() || category.getKind() != EntryKind.EXPENSE)
      throw new BusinessException("Escolha uma categoria ativa de despesa.");
    var standard = c.invoiceMonth(f.getPurchaseDate());
    var first = f.getFirstMonth() == null ? standard : f.getFirstMonth();
    if (Math.abs(java.time.temporal.ChronoUnit.MONTHS.between(standard, first)) > 1)
      throw new BusinessException(
          "O ajuste da primeira fatura está limitado ao mês anterior ou seguinte ao padrão.");
    if (c.closing(first).isBefore(f.getPurchaseDate()))
      throw new BusinessException("A primeira fatura não pode fechar antes da data da compra.");
    if (!standard.equals(first)
        && (f.getAssignmentReason() == null || f.getAssignmentReason().isBlank()))
      throw new BusinessException("Informe a justificativa para ajustar a primeira fatura.");
    if (f.getInstallments() < 1 || f.getInstallments() > 120)
      throw new BusinessException("Informe entre 1 e 120 parcelas.");
    var amounts = Installments.split(f.getTotal(), f.getInstallments());
    if (charges.committed(cardId).add(Money.positive(f.getTotal())).compareTo(c.getCreditLimit())
        > 0)
      throw new BusinessException(
          "A compra ultrapassa o limite disponível estimado. Confira o limite cadastrado e as"
              + " faturas pendentes.");
    var target = new ArrayList<CardInvoice>();
    for (int n = 0; n < amounts.size(); n++) {
      var month = first.plusMonths(n);
      var invoice =
          invoices
              .findByCardIdAndMonth(cardId, month.atDay(1))
              .orElseGet(() -> invoices.saveAndFlush(new CardInvoice(c, month)));
      if (invoice.isPaid())
        throw new BusinessException(
            "Há parcela destinada a uma fatura quitada. Estorne a quitação antes de corrigir a"
                + " composição.");
      target.add(invoice);
    }
    var p = purchases.saveAndFlush(new CardPurchase(c, f, category, first));
    for (int n = 0; n < amounts.size(); n++)
      charges.save(new CardCharge(p, target.get(n), n + 1, amounts.get(n)));
  }

  @Transactional
  public void cancelPurchase(Long cardId, Long purchaseId, CancellationForm f) {
    if (!operations.claim(f.getOperationId(), "cancel-purchase:" + purchaseId)) return;
    lockCard(cardId);
    var p =
        purchases
            .lock(purchaseId)
            .orElseThrow(() -> new BusinessException("Compra não encontrada."));
    if (!p.getCard().getId().equals(cardId)) throw new BusinessException("Compra de outro cartão.");
    if (p.isCancelled()) throw new BusinessException("Esta compra já foi cancelada.");
    if (f.getReason() == null || f.getReason().isBlank())
      throw new BusinessException("Informe a justificativa do cancelamento.");
    for (var charge : charges.findByPurchaseIdOrderByPositionAsc(purchaseId))
      if (lockInvoice(charge.getInvoice().getId()).isPaid())
        throw new BusinessException(
            "Estorne todas as faturas quitadas desta compra antes de corrigir o registro. Uma"
                + " devolução posterior não é um cancelamento.");
    p.cancel(f.getReason().trim());
  }

  @Transactional
  public void pay(Long invoiceId, InvoicePaymentForm f) {
    if (!operations.claim(f.getOperationId(), "pay-invoice:" + invoiceId)) return;
    lockCard(
        invoices
            .cardId(invoiceId)
            .orElseThrow(() -> new BusinessException("Fatura não encontrada.")));
    var i = lockInvoice(invoiceId);
    if (i.isPaid()) throw new BusinessException("Esta fatura já foi quitada.");
    var total = Money.positive(charges.total(invoiceId));
    var a = accounts.lock(f.getAccountId());
    accounts.validatePosting(a, f.getDate());
    i.pay(total, f.getDate());
    movements.save(AccountMovement.invoicePayment(a, i, total, f.getDate(), f.getOperationId()));
  }

  @Transactional
  public void reverse(Long invoiceId, UUID token) {
    if (!operations.claim(token, "reverse-invoice:" + invoiceId)) return;
    lockCard(
        invoices
            .cardId(invoiceId)
            .orElseThrow(() -> new BusinessException("Fatura não encontrada.")));
    var i = lockInvoice(invoiceId);
    if (!i.isPaid()) throw new BusinessException("Somente faturas quitadas podem ser estornadas.");
    var originals = movements.unreversedInvoice(invoiceId);
    if (originals.size() != 1) throw new BusinessException("Histórico de quitação inconsistente.");
    var original = originals.getFirst();
    accounts.lock(original.getAccount().getId());
    movements.save(original.reversal(token));
    i.reopen();
  }
}
