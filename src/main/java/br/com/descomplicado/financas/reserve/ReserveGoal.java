package br.com.descomplicado.financas.reserve;

import br.com.descomplicado.financas.account.BankAccount;
import br.com.descomplicado.financas.shared.Money;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "reserve_goal")
public class ReserveGoal {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Version private Long version;

  @Column(nullable = false, length = 80)
  private String name;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "account_id")
  private BankAccount account;

  @Column(name = "target_amount", nullable = false, precision = 19, scale = 2)
  private BigDecimal targetAmount;

  @Column(name = "target_date")
  private LocalDate targetDate;

  @Column(length = 1000)
  private String notes;

  @Column(nullable = false)
  private boolean active = true;

  protected ReserveGoal() {}

  public ReserveGoal(ReserveForm f, BankAccount account) {
    update(f, account);
  }

  public void update(ReserveForm f, BankAccount account) {
    name = f.getName().trim();
    this.account = account;
    targetAmount = Money.positive(f.getTargetAmount());
    targetDate = f.getTargetDate();
    notes = f.getNotes();
    active = f.getActive();
  }

  public ReserveForm form() {
    var f = new ReserveForm();
    f.setName(name);
    f.setAccountId(account.getId());
    f.setTargetAmount(targetAmount);
    f.setTargetDate(targetDate);
    f.setNotes(notes);
    f.setActive(active);
    f.setVersion(version);
    return f;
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

  public BankAccount getAccount() {
    return account;
  }

  public BigDecimal getTargetAmount() {
    return targetAmount;
  }

  public LocalDate getTargetDate() {
    return targetDate;
  }

  public String getNotes() {
    return notes;
  }

  public boolean isActive() {
    return active;
  }
}
