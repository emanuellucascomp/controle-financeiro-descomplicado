package br.com.descomplicado.financas.account;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;

public class AdjustmentForm {
  @NotNull
  @Digits(integer = 17, fraction = 2)
  private BigDecimal amount;

  @NotNull
  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
  private LocalDate date;

  @NotBlank
  @Size(max = 160)
  private String reason;

  @NotNull private UUID operationId = UUID.randomUUID();

  public BigDecimal getAmount() {
    return amount;
  }

  public void setAmount(BigDecimal value) {
    this.amount = value;
  }

  public LocalDate getDate() {
    return date;
  }

  public void setDate(LocalDate value) {
    this.date = value;
  }

  public String getReason() {
    return reason;
  }

  public void setReason(String value) {
    this.reason = value;
  }

  public UUID getOperationId() {
    return operationId;
  }

  public void setOperationId(UUID value) {
    this.operationId = value;
  }
}
