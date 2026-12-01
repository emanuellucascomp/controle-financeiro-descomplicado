package br.com.descomplicado.financas.account;

import br.com.descomplicado.financas.shared.Money;
import br.com.descomplicado.financas.transaction.FinancialEntry;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "account_movement")
public class AccountMovement {
  public enum Kind {
    INCOME("Receita"),
    INVOICE("Quitação de fatura"),
    EXPENSE("Despesa"),
    TRANSFER("Transferência"),
    ADJUSTMENT("Ajuste"),
    REVERSAL("Estorno");
    private final String label;

    Kind(String label) {
      this.label = label;
    }

    public String getLabel() {
      return label;
    }
  }

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "account_id")
  private BankAccount account;

  @Column(nullable = false, precision = 19, scale = 2)
  private BigDecimal amount;

  @Column(name = "financial_date", nullable = false)
  private LocalDate financialDate;

  @Column(nullable = false, length = 240)
  private String description;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 12)
  private Kind kind;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "entry_id")
  private FinancialEntry entry;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "transfer_id")
  private AccountTransfer transfer;

  @OneToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "reversal_of")
  private AccountMovement reversalOf;

  @Column(name = "operation_id", nullable = false)
  private UUID operationId;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "invoice_id")
  private br.com.descomplicado.financas.creditcard.CardInvoice invoice;

  public static AccountMovement invoicePayment(
      BankAccount account,
      br.com.descomplicado.financas.creditcard.CardInvoice invoice,
      BigDecimal total,
      LocalDate date,
      UUID operationId) {
    var movement =
        new AccountMovement(
            account,
            total.negate(),
            date,
            "Quitação de fatura: " + invoice.getCard().getName(),
            Kind.INVOICE,
            null,
            null,
            operationId);
    movement.invoice = invoice;
    return movement;
  }

  protected AccountMovement() {}

  public AccountMovement(
      BankAccount account,
      BigDecimal amount,
      LocalDate date,
      String description,
      Kind kind,
      FinancialEntry entry,
      AccountTransfer transfer,
      UUID operationId) {
    this.account = account;
    this.amount = Money.of(amount);
    this.financialDate = date;
    this.description = description;
    this.kind = kind;
    this.entry = entry;
    this.transfer = transfer;
    this.operationId = operationId;
  }

  public AccountMovement reversal(UUID operationId) {
    var reversed =
        new AccountMovement(
            account,
            amount.negate(),
            financialDate,
            "Estorno: " + description,
            Kind.REVERSAL,
            entry,
            transfer,
            operationId);
    reversed.reversalOf = this;
    reversed.invoice = invoice;
    return reversed;
  }

  public Long getId() {
    return id;
  }

  public BankAccount getAccount() {
    return account;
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

  public Kind getKind() {
    return kind;
  }

  public AccountMovement getReversalOf() {
    return reversalOf;
  }
}
