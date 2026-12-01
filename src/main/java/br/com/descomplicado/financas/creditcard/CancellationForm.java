package br.com.descomplicado.financas.creditcard;

import jakarta.validation.constraints.*;
import java.time.*;
import java.util.UUID;

public class CancellationForm {
  @NotBlank
  @Size(max = 240)
  private String reason;

  @NotNull private UUID operationId = UUID.randomUUID();

  public String getReason() {
    return reason;
  }

  public void setReason(String value) {
    reason = value;
  }

  public UUID getOperationId() {
    return operationId;
  }

  public void setOperationId(UUID value) {
    operationId = value;
  }
}
