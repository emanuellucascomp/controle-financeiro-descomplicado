package br.com.descomplicado.financas.financing;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;

public class FinancingForm {
  @NotBlank
  @Size(max = 160)
  private String description;

  @NotNull
  @DecimalMin("0.01")
  @Digits(integer = 17, fraction = 2)
  private BigDecimal totalNominal;

  @NotNull
  @Min(1)
  @Max(600)
  private Integer installments = 12;

  @NotNull
  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
  private LocalDate firstDueDate;

  @NotNull private Long categoryId;
  @NotNull private Long accountId;
  @NotNull private UUID operationId = UUID.randomUUID();

  public String getDescription() {
    return description;
  }

  public void setDescription(String value) {
    description = value;
  }

  public BigDecimal getTotalNominal() {
    return totalNominal;
  }

  public void setTotalNominal(BigDecimal value) {
    totalNominal = value;
  }

  public Integer getInstallments() {
    return installments;
  }

  public void setInstallments(Integer value) {
    installments = value;
  }

  public LocalDate getFirstDueDate() {
    return firstDueDate;
  }

  public void setFirstDueDate(LocalDate value) {
    firstDueDate = value;
  }

  public Long getCategoryId() {
    return categoryId;
  }

  public void setCategoryId(Long value) {
    categoryId = value;
  }

  public Long getAccountId() {
    return accountId;
  }

  public void setAccountId(Long value) {
    accountId = value;
  }

  public UUID getOperationId() {
    return operationId;
  }

  public void setOperationId(UUID value) {
    operationId = value;
  }
}
