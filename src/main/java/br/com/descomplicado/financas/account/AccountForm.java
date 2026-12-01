package br.com.descomplicado.financas.account;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;

public class AccountForm {
  @NotBlank
  @Size(max = 80)
  private String name;

  @NotBlank
  @Size(max = 100)
  private String institution;

  @NotNull private AccountType type = AccountType.CHECKING;

  @NotNull
  @Digits(integer = 17, fraction = 2)
  private BigDecimal openingBalance = BigDecimal.ZERO;

  @NotNull
  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
  private LocalDate openingDate;

  @NotNull private Boolean active = true;

  private Long version = 0L;
  @NotNull private UUID operationId = UUID.randomUUID();

  public String getName() {
    return name;
  }

  public void setName(String value) {
    this.name = value;
  }

  public String getInstitution() {
    return institution;
  }

  public void setInstitution(String value) {
    this.institution = value;
  }

  public AccountType getType() {
    return type;
  }

  public void setType(AccountType value) {
    this.type = value;
  }

  public BigDecimal getOpeningBalance() {
    return openingBalance;
  }

  public void setOpeningBalance(BigDecimal value) {
    this.openingBalance = value;
  }

  public LocalDate getOpeningDate() {
    return openingDate;
  }

  public void setOpeningDate(LocalDate value) {
    this.openingDate = value;
  }

  public Boolean getActive() {
    return active;
  }

  public void setActive(Boolean value) {
    this.active = value;
  }

  public Long getVersion() {
    return version;
  }

  public void setVersion(Long value) {
    this.version = value;
  }

  public UUID getOperationId() {
    return operationId;
  }

  public void setOperationId(UUID value) {
    this.operationId = value;
  }
}
