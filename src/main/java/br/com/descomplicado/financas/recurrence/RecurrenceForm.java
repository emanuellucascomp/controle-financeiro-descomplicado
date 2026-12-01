package br.com.descomplicado.financas.recurrence;

import br.com.descomplicado.financas.transaction.*;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;

public class RecurrenceForm {
  @NotNull private EntryKind kind = EntryKind.EXPENSE;

  @NotBlank
  @Size(max = 160)
  private String description;

  @NotNull
  @DecimalMin("0.01")
  @Digits(integer = 17, fraction = 2)
  private BigDecimal amount;

  @NotNull private Long categoryId;
  @NotNull private Long accountId;
  @NotNull private PaymentMethod paymentMethod = PaymentMethod.PIX;

  @NotNull
  @DateTimeFormat(pattern = "yyyy-MM")
  private YearMonth startMonth;

  @DateTimeFormat(pattern = "yyyy-MM")
  private YearMonth endMonth;

  @NotNull
  @Min(1)
  @Max(12)
  private Integer intervalMonths = 1;

  @NotNull
  @Min(1)
  @Max(31)
  private Integer dueDay = 1;

  @NotNull private Long version = 0L;
  @NotNull private UUID operationId = UUID.randomUUID();

  public EntryKind getKind() {
    return kind;
  }

  public void setKind(EntryKind value) {
    kind = value;
  }

  public String getDescription() {
    return description;
  }

  public void setDescription(String value) {
    description = value;
  }

  public BigDecimal getAmount() {
    return amount;
  }

  public void setAmount(BigDecimal value) {
    amount = value;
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

  public PaymentMethod getPaymentMethod() {
    return paymentMethod;
  }

  public void setPaymentMethod(PaymentMethod value) {
    paymentMethod = value;
  }

  public YearMonth getStartMonth() {
    return startMonth;
  }

  public void setStartMonth(YearMonth value) {
    startMonth = value;
  }

  public YearMonth getEndMonth() {
    return endMonth;
  }

  public void setEndMonth(YearMonth value) {
    endMonth = value;
  }

  public Integer getIntervalMonths() {
    return intervalMonths;
  }

  public void setIntervalMonths(Integer value) {
    intervalMonths = value;
  }

  public Integer getDueDay() {
    return dueDay;
  }

  public void setDueDay(Integer value) {
    dueDay = value;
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
