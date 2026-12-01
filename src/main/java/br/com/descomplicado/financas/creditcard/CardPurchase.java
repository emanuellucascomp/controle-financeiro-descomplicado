package br.com.descomplicado.financas.creditcard;

import br.com.descomplicado.financas.category.Category;
import br.com.descomplicado.financas.shared.Money;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;

@Entity
@Table(name = "card_purchase")
public class CardPurchase {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "card_id")
  private CreditCard card;

  @Column(nullable = false, length = 160)
  private String description;

  @Column(nullable = false, precision = 19, scale = 2)
  private BigDecimal total;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "category_id")
  private Category category;

  @Column(name = "purchase_date", nullable = false)
  private LocalDate purchaseDate;

  @Column(nullable = false)
  private int installments;

  @Column(name = "default_month", nullable = false)
  private LocalDate defaultMonth;

  @Column(name = "first_month", nullable = false)
  private LocalDate firstMonth;

  @Column(name = "assignment_reason", length = 240)
  private String assignmentReason;

  @Column(nullable = false)
  private boolean cancelled;

  @Column(name = "cancellation_reason", length = 240)
  private String cancellationReason;

  protected CardPurchase() {}

  public CardPurchase(CreditCard c, PurchaseForm f, Category category, YearMonth first) {
    card = c;
    description = f.getDescription().trim();
    total = Money.positive(f.getTotal());
    this.category = category;
    purchaseDate = f.getPurchaseDate();
    installments = f.getInstallments();
    defaultMonth = c.invoiceMonth(purchaseDate).atDay(1);
    firstMonth = first.atDay(1);
    assignmentReason = f.getAssignmentReason();
  }

  public void cancel(String reason) {
    cancelled = true;
    cancellationReason = reason;
  }

  public Long getId() {
    return id;
  }

  public CreditCard getCard() {
    return card;
  }

  public String getDescription() {
    return description;
  }

  public BigDecimal getTotal() {
    return total;
  }

  public Category getCategory() {
    return category;
  }

  public LocalDate getPurchaseDate() {
    return purchaseDate;
  }

  public int getInstallments() {
    return installments;
  }

  public LocalDate getDefaultMonth() {
    return defaultMonth;
  }

  public LocalDate getFirstMonth() {
    return firstMonth;
  }

  public String getAssignmentReason() {
    return assignmentReason;
  }

  public boolean isCancelled() {
    return cancelled;
  }

  public String getCancellationReason() {
    return cancellationReason;
  }
}
