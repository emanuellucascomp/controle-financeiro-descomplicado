package br.com.descomplicado.financas.creditcard;

import jakarta.validation.constraints.*;
import java.time.*;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;

public class InvoicePaymentForm {
  @NotNull private Long accountId;

  @NotNull
  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
  private LocalDate date;

  @NotNull private UUID operationId = UUID.randomUUID();

  public Long getAccountId() {
    return accountId;
  }

  public void setAccountId(Long value) {
    accountId = value;
  }

  public LocalDate getDate() {
    return date;
  }

  public void setDate(LocalDate value) {
    date = value;
  }

  public UUID getOperationId() {
    return operationId;
  }

  public void setOperationId(UUID value) {
    operationId = value;
  }
}
