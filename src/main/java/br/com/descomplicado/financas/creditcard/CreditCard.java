package br.com.descomplicado.financas.creditcard;

import br.com.descomplicado.financas.installment.Installments;
import br.com.descomplicado.financas.shared.Money;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;

@Entity
@Table(name = "credit_card")
public class CreditCard {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Version private Long version;

  @Column(nullable = false, length = 80)
  private String name;

  @Column(name = "credit_limit", nullable = false, precision = 19, scale = 2)
  private BigDecimal creditLimit;

  @Column(name = "closing_day", nullable = false)
  private int closingDay;

  @Column(name = "due_day", nullable = false)
  private int dueDay;

  @Column(nullable = false)
  private boolean active = true;

  protected CreditCard() {}

  public CreditCard(CardForm f) {
    update(f);
  }

  public void update(CardForm f) {
    name = f.getName().trim();
    creditLimit = Money.positive(f.getCreditLimit());
    closingDay = f.getClosingDay();
    dueDay = f.getDueDay();
    active = f.getActive();
  }

  public CardForm form() {
    var f = new CardForm();
    f.setName(name);
    f.setCreditLimit(creditLimit);
    f.setClosingDay(closingDay);
    f.setDueDay(dueDay);
    f.setActive(active);
    f.setVersion(version);
    return f;
  }

  public YearMonth invoiceMonth(LocalDate purchase) {
    var month = YearMonth.from(purchase);
    return purchase.isBefore(Installments.date(month, closingDay)) ? month : month.plusMonths(1);
  }

  public LocalDate closing(YearMonth month) {
    return Installments.date(month, closingDay);
  }

  public LocalDate due(YearMonth month) {
    var date = Installments.date(month, dueDay);
    return date.isAfter(closing(month)) ? date : Installments.date(month.plusMonths(1), dueDay);
  }

  public Long getId() {
    return id;
  }

  public Long getVersion() {
    return version;
  }

  public String getName() {
    return name;
  }

  public BigDecimal getCreditLimit() {
    return creditLimit;
  }

  public int getClosingDay() {
    return closingDay;
  }

  public int getDueDay() {
    return dueDay;
  }

  public boolean isActive() {
    return active;
  }
}
