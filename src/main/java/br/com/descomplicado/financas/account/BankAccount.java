package br.com.descomplicado.financas.account;

import br.com.descomplicado.financas.shared.Money;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "bank_account")
public class BankAccount {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Version private Long version;

  @Column(nullable = false, length = 80)
  private String name;

  @Column(nullable = false, length = 100)
  private String institution;

  @Enumerated(EnumType.STRING)
  @Column(name = "account_type", nullable = false, length = 20)
  private AccountType type;

  @Column(name = "opening_balance", nullable = false, precision = 19, scale = 2)
  private BigDecimal openingBalance;

  @Column(name = "opening_date", nullable = false)
  private LocalDate openingDate;

  @Column(nullable = false)
  private boolean active;

  protected BankAccount() {}

  public BankAccount(AccountForm form) {
    update(form);
  }

  public void update(AccountForm form) {
    name = form.getName().trim();
    institution = form.getInstitution().trim();
    type = form.getType();
    openingBalance = Money.of(form.getOpeningBalance());
    openingDate = form.getOpeningDate();
    active = form.getActive();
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

  public String getInstitution() {
    return institution;
  }

  public AccountType getType() {
    return type;
  }

  public BigDecimal getOpeningBalance() {
    return openingBalance;
  }

  public LocalDate getOpeningDate() {
    return openingDate;
  }

  public boolean isActive() {
    return active;
  }
}
