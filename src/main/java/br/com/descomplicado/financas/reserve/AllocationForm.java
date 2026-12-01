package br.com.descomplicado.financas.reserve;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.UUID;

public class AllocationForm {
  @NotNull
  @DecimalMin("0.01")
  @Digits(integer = 17, fraction = 2)
  private BigDecimal amount;

  @NotBlank
  @Size(max = 240)
  private String description;

  @NotNull private Long version = 0L;

  @NotNull private UUID operationId = UUID.randomUUID();

  public BigDecimal getAmount() {
    return amount;
  }

  public void setAmount(BigDecimal value) {
    amount = value;
  }

  public String getDescription() {
    return description;
  }

  public void setDescription(String value) {
    description = value;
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
