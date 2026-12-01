package br.com.descomplicado.financas.creditcard;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;

@Entity
@Table(name = "card_invoice")
public class CardInvoice {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Version private Long version;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "card_id")
  private CreditCard card;

  @Column(nullable = false)
  private LocalDate month;

  @Column(name = "closing_date", nullable = false)
  private LocalDate closingDate;

  @Column(name = "due_date", nullable = false)
  private LocalDate dueDate;

  @Column(name = "paid_amount", precision = 19, scale = 2)
  private BigDecimal paidAmount;

  @Column(name = "paid_date")
  private LocalDate paidDate;

  protected CardInvoice() {}

  public CardInvoice(CreditCard card, YearMonth month) {
    this.card = card;
    this.month = month.atDay(1);
    closingDate = card.closing(month);
    dueDate = card.due(month);
  }

  public void pay(BigDecimal amount, LocalDate date) {
    paidAmount = amount;
    paidDate = date;
  }

  public void reopen() {
    paidAmount = null;
    paidDate = null;
  }

  public boolean isPaid() {
    return paidAmount != null;
  }

  public Long getId() {
    return id;
  }

  public CreditCard getCard() {
    return card;
  }

  public LocalDate getMonth() {
    return month;
  }

  public LocalDate getClosingDate() {
    return closingDate;
  }

  public LocalDate getDueDate() {
    return dueDate;
  }

  public BigDecimal getPaidAmount() {
    return paidAmount;
  }

  public LocalDate getPaidDate() {
    return paidDate;
  }
}
