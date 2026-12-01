package br.com.descomplicado.financas.creditcard;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;

public class PurchaseForm {
  @NotBlank
  @Size(max = 160)
  private String description;

  @NotNull
  @DecimalMin("0.01")
  @Digits(integer = 17, fraction = 2)
  private BigDecimal total;

  @NotNull private Long categoryId;

  @NotNull
  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
  private LocalDate purchaseDate;

  @NotNull
  @Min(1)
  @Max(120)
  private Integer installments = 1;

  @DateTimeFormat(pattern = "yyyy-MM")
  private YearMonth firstMonth;

  @Size(max = 240)
  private String assignmentReason;

  @NotNull private UUID operationId = UUID.randomUUID();

  public String getDescription() {
    return description;
  }

  public void setDescription(String value) {
    description = value;
  }

  public BigDecimal getTotal() {
    return total;
  }

  public void setTotal(BigDecimal value) {
    total = value;
  }

  public Long getCategoryId() {
    return categoryId;
  }

  public void setCategoryId(Long value) {
    categoryId = value;
  }

  public LocalDate getPurchaseDate() {
    return purchaseDate;
  }

  public void setPurchaseDate(LocalDate value) {
    purchaseDate = value;
  }

  public Integer getInstallments() {
    return installments;
  }

  public void setInstallments(Integer value) {
    installments = value;
  }

  public YearMonth getFirstMonth() {
    return firstMonth;
  }

  public void setFirstMonth(YearMonth value) {
    firstMonth = value;
  }

  public String getAssignmentReason() {
    return assignmentReason;
  }

  public void setAssignmentReason(String value) {
    assignmentReason = value;
  }

  public UUID getOperationId() {
    return operationId;
  }

  public void setOperationId(UUID value) {
    operationId = value;
  }
}
