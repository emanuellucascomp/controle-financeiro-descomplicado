package br.com.descomplicado.financas.account;

import br.com.descomplicado.financas.shared.Money;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "account_transfer")
public class AccountTransfer {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Version private Long version;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "source_id")
  private BankAccount source;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "destination_id")
  private BankAccount destination;

  @Column(nullable = false, precision = 19, scale = 2)
  private BigDecimal amount;

  @Column(name = "financial_date", nullable = false)
  private LocalDate financialDate;

  @Column(nullable = false, length = 160)
  private String description;

  @Column(nullable = false)
  private boolean reversed;

  protected AccountTransfer() {}

  public AccountTransfer(BankAccount source, BankAccount destination, TransferForm form) {
    this.source = source;
    this.destination = destination;
    amount = Money.positive(form.getAmount());
    financialDate = form.getDate();
    description = form.getDescription().trim();
  }

  public void reverse() {
    reversed = true;
  }

  public Long getId() {
    return id;
  }

  public BankAccount getSource() {
    return source;
  }

  public BankAccount getDestination() {
    return destination;
  }

  public BigDecimal getAmount() {
    return amount;
  }

  public LocalDate getFinancialDate() {
    return financialDate;
  }

  public String getDescription() {
    return description;
  }

  public boolean isReversed() {
    return reversed;
  }
}
