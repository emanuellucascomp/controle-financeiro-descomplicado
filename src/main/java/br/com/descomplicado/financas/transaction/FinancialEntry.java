package br.com.descomplicado.financas.transaction;

import br.com.descomplicado.financas.account.BankAccount;
import br.com.descomplicado.financas.category.Category;
import br.com.descomplicado.financas.shared.Money;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "financial_entry")
public class FinancialEntry {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Version private Long version;

  @Column(name = "recurrence_id")
  private Long recurrenceId;

  @Column(name = "financing_id")
  private Long financingId;

  @Column(name = "installment_number")
  private Integer installmentNumber;

  public void identifyFinancing(Long contractId, int number) {
    if (financingId != null || recurrenceId != null)
      throw new IllegalStateException("Lançamento já vinculado.");
    financingId = java.util.Objects.requireNonNull(contractId);
    installmentNumber = number;
  }

  public Long getFinancingId() {
    return financingId;
  }

  @Column(name = "recurrence_month")
  private LocalDate recurrenceMonth;

  public void identifyOccurrence(Long ruleId, LocalDate month) {
    if (recurrenceId != null || financingId != null)
      throw new IllegalStateException("Ocorrência já identificada.");
    recurrenceId = java.util.Objects.requireNonNull(ruleId);
    recurrenceMonth = month.withDayOfMonth(1);
  }

  public Long getRecurrenceId() {
    return recurrenceId;
  }

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 10)
  private EntryKind kind;

  @Column(nullable = false, length = 160)
  private String description;

  @Column(name = "expected_amount", nullable = false, precision = 19, scale = 2)
  private BigDecimal expectedAmount;

  @Column(name = "actual_amount", precision = 19, scale = 2)
  private BigDecimal actualAmount;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "category_id")
  private Category category;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "account_id")
  private BankAccount account;

  @Column(name = "due_date", nullable = false)
  private LocalDate dueDate;

  @Column(name = "actual_date")
  private LocalDate actualDate;

  @Column(nullable = false)
  private LocalDate competence;

  @Enumerated(EnumType.STRING)
  @Column(name = "payment_method", nullable = false, length = 20)
  private PaymentMethod paymentMethod;

  @Column(length = 80)
  private String responsible;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 12)
  private EntryStatus status = EntryStatus.PENDING;

  @Column(length = 2000)
  private String notes;

  protected FinancialEntry() {}

  public FinancialEntry(EntryKind kind, EntryForm form, Category category, BankAccount account) {
    this.kind = kind;
    update(form, category, account);
  }

  public void update(EntryForm form, Category category, BankAccount account) {
    description = form.getDescription().trim();
    expectedAmount = Money.positive(form.getExpectedAmount());
    this.category = category;
    this.account = account;
    dueDate = form.getDueDate();
    competence = form.getCompetence().atDay(1);
    paymentMethod = form.getPaymentMethod();
    responsible = form.getResponsible();
    notes = form.getNotes();
  }

  public void settle(BigDecimal amount, LocalDate date) {
    actualAmount = Money.positive(amount);
    actualDate = date;
    status = EntryStatus.COMPLETED;
  }

  public void reopen() {
    actualAmount = null;
    actualDate = null;
    status = EntryStatus.PENDING;
  }

  public void cancel() {
    status = EntryStatus.CANCELLED;
  }

  public Long getId() {
    return id;
  }

  public Long getVersion() {
    return version;
  }

  public EntryKind getKind() {
    return kind;
  }

  public String getDescription() {
    return description;
  }

  public BigDecimal getExpectedAmount() {
    return expectedAmount;
  }

  public BigDecimal getActualAmount() {
    return actualAmount;
  }

  public Category getCategory() {
    return category;
  }

  public BankAccount getAccount() {
    return account;
  }

  public LocalDate getDueDate() {
    return dueDate;
  }

  public LocalDate getActualDate() {
    return actualDate;
  }

  public LocalDate getCompetence() {
    return competence;
  }

  public PaymentMethod getPaymentMethod() {
    return paymentMethod;
  }

  public String getResponsible() {
    return responsible;
  }

  public String getNotes() {
    return notes;
  }

  public EntryStatus getStatus() {
    return status;
  }
}
