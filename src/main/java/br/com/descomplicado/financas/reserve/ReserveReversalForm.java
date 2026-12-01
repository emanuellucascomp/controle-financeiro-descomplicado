package br.com.descomplicado.financas.reserve;

import jakarta.validation.constraints.*;
import java.util.UUID;

public class ReserveReversalForm {
  @NotBlank
  @Size(max = 240)
  private String description;

  @NotNull private UUID operationId = UUID.randomUUID();

  public String getDescription() {
    return description;
  }

  public void setDescription(String value) {
    description = value;
  }

  public UUID getOperationId() {
    return operationId;
  }

  public void setOperationId(UUID value) {
    operationId = value;
  }
}
