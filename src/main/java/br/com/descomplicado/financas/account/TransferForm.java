package br.com.descomplicado.financas.account;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;

public class TransferForm {
  @NotNull private Long sourceId;
  @NotNull private Long destinationId;

  @NotNull
  @DecimalMin("0.01")
  @Digits(integer = 17, fraction = 2)
  private BigDecimal amount;

  @NotNull
  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
  private LocalDate date;

  @NotBlank
  @Size(max = 160)
  private String description = "Transferência entre contas";

  @NotNull private UUID operationId = UUID.randomUUID();

  public Long getSourceId() {
    return sourceId;
  }

  public void setSourceId(Long value) {
    this.sourceId = value;
  }

  public Long getDestinationId() {
    return destinationId;
  }

  public void setDestinationId(Long value) {
    this.destinationId = value;
  }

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

  public String getDescription() {
    return description;
  }

  public void setDescription(String value) {
    this.description = value;
  }

  public UUID getOperationId() {
    return operationId;
  }

  public void setOperationId(UUID value) {
    this.operationId = value;
  }
}
