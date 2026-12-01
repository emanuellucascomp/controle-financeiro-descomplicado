package br.com.descomplicado.financas.reserve;

import br.com.descomplicado.financas.account.*;
import br.com.descomplicado.financas.shared.Money;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Histórico de alocação. Não representa uma movimentação bancária. */
@Entity
@Table(name = "reserve_movement")
public class ReserveMovement {
  public enum Kind {
    ALLOCATE("Alocação"),
    RELEASE("Liberação"),
    YIELD("Rendimento vinculado"),
    REVERSAL("Estorno de alocação");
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
  @JoinColumn(name = "reserve_id")
  private ReserveGoal reserve;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "account_id")
  private BankAccount account;

  @Column(nullable = false, precision = 19, scale = 2)
  private BigDecimal amount;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 12)
  private Kind kind;

  @Column(name = "financial_date", nullable = false)
  private LocalDate financialDate;

  @Column(nullable = false, length = 240)
  private String description;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "source_movement_id")
  private AccountMovement sourceMovement;

  @Enumerated(EnumType.STRING)
  @Column(name = "source_kind", length = 12)
  private AccountMovement.Kind sourceKind;

  @OneToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "reversal_of")
  private ReserveMovement reversalOf;

  @Column(name = "operation_id", nullable = false)
  private UUID operationId;

  protected ReserveMovement() {}

  public ReserveMovement(
      ReserveGoal reserve,
      BigDecimal amount,
      Kind kind,
      LocalDate date,
      String description,
      AccountMovement source,
      UUID token) {
    this.reserve = reserve;
    account = reserve.getAccount();
    this.amount = Money.of(amount);
    this.kind = kind;
    financialDate = date;
    this.description = description.trim();
    sourceMovement = source;
    sourceKind = source == null ? null : AccountMovement.Kind.INCOME;
    operationId = token;
  }

  public ReserveMovement reversal(String reason, UUID token) {
    var r =
        new ReserveMovement(
            reserve, amount.negate(), Kind.REVERSAL, financialDate, reason, null, token);
    r.reversalOf = this;
    return r;
  }

  public Long getId() {
    return id;
  }

  public ReserveGoal getReserve() {
    return reserve;
  }

  public BankAccount getAccount() {
    return account;
  }

  public BigDecimal getAmount() {
    return amount;
  }

  public Kind getKind() {
    return kind;
  }

  public LocalDate getFinancialDate() {
    return financialDate;
  }

  public String getDescription() {
    return description;
  }

  public AccountMovement getSourceMovement() {
    return sourceMovement;
  }

  public ReserveMovement getReversalOf() {
    return reversalOf;
  }
}
