package br.com.descomplicado.financas.creditcard;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "card_charge")
public class CardCharge {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "purchase_id")
  private CardPurchase purchase;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "invoice_id")
  private CardInvoice invoice;

  @Column(name = "card_id", nullable = false)
  private Long cardId;

  @Column(nullable = false)
  private int position;

  @Column(nullable = false, precision = 19, scale = 2)
  private BigDecimal amount;

  protected CardCharge() {}

  public CardCharge(CardPurchase p, CardInvoice i, int position, BigDecimal amount) {
    purchase = p;
    invoice = i;
    cardId = p.getCard().getId();
    this.position = position;
    this.amount = amount;
  }

  public Long getId() {
    return id;
  }

  public CardPurchase getPurchase() {
    return purchase;
  }

  public CardInvoice getInvoice() {
    return invoice;
  }

  public int getPosition() {
    return position;
  }

  public BigDecimal getAmount() {
    return amount;
  }
}
