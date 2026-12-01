package br.com.descomplicado.financas.creditcard;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.UUID;

public class CardForm {
  @NotBlank
  @Size(max = 80)
  private String name;

  @NotNull
  @DecimalMin("0.01")
  @Digits(integer = 17, fraction = 2)
  private BigDecimal creditLimit;

  @NotNull
  @Min(1)
  @Max(31)
  private Integer closingDay = 20;

  @NotNull
  @Min(1)
  @Max(31)
  private Integer dueDay = 28;

  @NotNull private Boolean active = true;
  @NotNull private Long version = 0L;
  @NotNull private UUID operationId = UUID.randomUUID();

  public String getName() {
    return name;
  }

  public void setName(String value) {
    name = value;
  }

  public BigDecimal getCreditLimit() {
    return creditLimit;
  }

  public void setCreditLimit(BigDecimal value) {
    creditLimit = value;
  }

  public Integer getClosingDay() {
    return closingDay;
  }

  public void setClosingDay(Integer value) {
    closingDay = value;
  }

  public Integer getDueDay() {
    return dueDay;
  }

  public void setDueDay(Integer value) {
    dueDay = value;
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
