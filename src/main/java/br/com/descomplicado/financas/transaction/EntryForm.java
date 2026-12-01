package br.com.descomplicado.financas.transaction;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;

public class EntryForm {
  @NotBlank
  @Size(max = 160)
  private String description;

  @NotNull
  @DecimalMin("0.01")
  @Digits(integer = 17, fraction = 2)
  private BigDecimal expectedAmount;

  @NotNull private Long categoryId;
  @NotNull private Long accountId;

  @NotNull
  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
  private LocalDate dueDate;

  @NotNull
  @DateTimeFormat(pattern = "yyyy-MM")
  private YearMonth competence;

  @NotNull private PaymentMethod paymentMethod = PaymentMethod.PIX;

  @Size(max = 80)
  private String responsible;

  @Size(max = 2000)
  private String notes;

  private Long version = 0L;
  @NotNull private UUID operationId = UUID.randomUUID();

  public String getDescription() {
    return description;
  }

  public void setDescription(String value) {
    this.description = value;
  }

  public BigDecimal getExpectedAmount() {
    return expectedAmount;
  }

  public void setExpectedAmount(BigDecimal value) {
    this.expectedAmount = value;
  }

  public Long getCategoryId() {
    return categoryId;
  }

  public void setCategoryId(Long value) {
    this.categoryId = value;
  }

  public Long getAccountId() {
    return accountId;
  }

  public void setAccountId(Long value) {
    this.accountId = value;
  }

  public LocalDate getDueDate() {
    return dueDate;
  }

  public void setDueDate(LocalDate value) {
    this.dueDate = value;
  }

  public YearMonth getCompetence() {
    return competence;
  }

  public void setCompetence(YearMonth value) {
    this.competence = value;
  }

  public PaymentMethod getPaymentMethod() {
    return paymentMethod;
  }

  public void setPaymentMethod(PaymentMethod value) {
    this.paymentMethod = value;
  }

  public String getResponsible() {
    return responsible;
  }

  public void setResponsible(String value) {
    this.responsible = value;
  }

  public String getNotes() {
    return notes;
  }

  public void setNotes(String value) {
    this.notes = value;
  }

  public Long getVersion() {
    return version;
  }

  public void setVersion(Long value) {
    this.version = value;
  }

  public UUID getOperationId() {
    return operationId;
  }

  public void setOperationId(UUID value) {
    this.operationId = value;
  }
}
