package br.com.descomplicado.financas.reserve;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;

public class ReserveForm {
  @NotBlank
  @Size(max = 80)
  private String name;

  @NotNull private Long accountId;

  @NotNull
  @DecimalMin("0.01")
  @Digits(integer = 17, fraction = 2)
  private BigDecimal targetAmount;

  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
  private LocalDate targetDate;

  @Size(max = 1000)
  private String notes;

  @NotNull private Boolean active = true;
  @NotNull private Long version = 0L;
  @NotNull private UUID operationId = UUID.randomUUID();

  public String getName() {
    return name;
  }

  public void setName(String value) {
    name = value;
  }

  public Long getAccountId() {
    return accountId;
  }

  public void setAccountId(Long value) {
    accountId = value;
  }

  public BigDecimal getTargetAmount() {
    return targetAmount;
  }

  public void setTargetAmount(BigDecimal value) {
    targetAmount = value;
  }

  public LocalDate getTargetDate() {
    return targetDate;
  }

  public void setTargetDate(LocalDate value) {
    targetDate = value;
  }

  public String getNotes() {
    return notes;
  }

  public void setNotes(String value) {
    notes = value;
  }

  public Boolean getActive() {
    return active;
  }

  public void setActive(Boolean value) {
    active = value;
  }

  public Long getVersion() {
    return version;
  }

  public void setVersion(Long value) {
    version = value;
  }

  public UUID getOperationId() {
    return operationId;
  }

  public void setOperationId(UUID value) {
    operationId = value;
  }
}
