package br.com.descomplicado.financas.reserve;

import jakarta.validation.constraints.*;
import java.util.UUID;

public class YieldForm {
  @NotNull private Long sourceMovementId;

  @NotBlank
  @Size(max = 240)
  private String description;

  @NotNull private Long version = 0L;

  @NotNull private UUID operationId = UUID.randomUUID();

  public Long getSourceMovementId() {
    return sourceMovementId;
  }

  public void setSourceMovementId(Long value) {
    sourceMovementId = value;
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
