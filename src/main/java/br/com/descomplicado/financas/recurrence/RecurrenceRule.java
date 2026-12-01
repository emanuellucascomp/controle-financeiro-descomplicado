package br.com.descomplicado.financas.recurrence;

import br.com.descomplicado.financas.account.BankAccount;
import br.com.descomplicado.financas.category.Category;
import br.com.descomplicado.financas.shared.Money;
import br.com.descomplicado.financas.transaction.*;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;

@Entity
@Table(name = "recurrence_rule")
public class RecurrenceRule {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Version private Long version;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 10)
  private EntryKind kind;

  @Column(nullable = false, length = 160)
  private String description;

  @Column(nullable = false, precision = 19, scale = 2)
  private BigDecimal amount;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "category_id")
  private Category category;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "account_id")
  private BankAccount account;

  @Enumerated(EnumType.STRING)
  @Column(name = "payment_method", nullable = false, length = 20)
  private PaymentMethod paymentMethod;

  @Column(name = "start_month", nullable = false)
  private LocalDate startMonth;

  @Column(name = "end_month")
  private LocalDate endMonth;

  @Column(name = "interval_months", nullable = false)
  private int intervalMonths;

  @Column(name = "due_day", nullable = false)
  private int dueDay;

  @Column(nullable = false)
  private boolean active = true;

  protected RecurrenceRule() {}

  public RecurrenceRule(RecurrenceForm f, Category c, BankAccount a) {
    update(f, c, a);
  }

  public void update(RecurrenceForm f, Category c, BankAccount a) {
    kind = f.getKind();
    description = f.getDescription().trim();
    amount = Money.positive(f.getAmount());
    category = c;
    account = a;
    paymentMethod = f.getPaymentMethod();
    startMonth = f.getStartMonth().atDay(1);
    endMonth = f.getEndMonth() == null ? null : f.getEndMonth().atDay(1);
    intervalMonths = f.getIntervalMonths();
    dueDay = f.getDueDay();
  }

  public boolean occurs(YearMonth month) {
    long distance = java.time.temporal.ChronoUnit.MONTHS.between(YearMonth.from(startMonth), month);
    return distance >= 0
        && distance % intervalMonths == 0
        && (endMonth == null || !month.atDay(1).isAfter(endMonth));
  }

  public EntryForm occurrence(YearMonth month) {
    var f = new EntryForm();
    f.setDescription(description);
    f.setExpectedAmount(amount);
    f.setCategoryId(category.getId());
    f.setAccountId(account.getId());
    f.setPaymentMethod(paymentMethod);
    f.setCompetence(month);
    f.setDueDate(month.atDay(Math.min(dueDay, month.lengthOfMonth())));
    return f;
  }

  public RecurrenceForm form() {
    var f = new RecurrenceForm();
    f.setKind(kind);
    f.setDescription(description);
    f.setAmount(amount);
    f.setCategoryId(category.getId());
    f.setAccountId(account.getId());
    f.setPaymentMethod(paymentMethod);
    f.setStartMonth(YearMonth.from(startMonth));
    f.setEndMonth(endMonth == null ? null : YearMonth.from(endMonth));
    f.setIntervalMonths(intervalMonths);
    f.setDueDay(dueDay);
    f.setVersion(version);
    return f;
  }

  public void stop() {
    active = false;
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

  public BigDecimal getAmount() {
    return amount;
  }

  public Category getCategory() {
    return category;
  }

  public BankAccount getAccount() {
    return account;
  }

  public LocalDate getStartMonth() {
    return startMonth;
  }

  public LocalDate getEndMonth() {
    return endMonth;
  }

  public int getIntervalMonths() {
    return intervalMonths;
  }

  public int getDueDay() {
    return dueDay;
  }

  public boolean isActive() {
    return active;
  }
}
