package br.com.descomplicado.financas.planning;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;

public class ScenarioForm {
  @NotNull
  @DateTimeFormat(pattern = "yyyy-MM")
  private YearMonth month;

  @NotNull
  @DecimalMin("0.00")
  @Digits(integer = 17, fraction = 2)
  private BigDecimal extraIncome = BigDecimal.ZERO;

  @NotNull
  @DecimalMin("0.00")
  @Digits(integer = 17, fraction = 2)
  private BigDecimal extraExpense = BigDecimal.ZERO;

  @NotNull private UUID operationId = UUID.randomUUID();

  public YearMonth getMonth() {
    return month;
  }

  public void setMonth(YearMonth value) {
    month = value;
  }

  public BigDecimal getExtraIncome() {
    return extraIncome;
  }

  public void setExtraIncome(BigDecimal value) {
    extraIncome = value;
  }

  public BigDecimal getExtraExpense() {
    return extraExpense;
  }

  public void setExtraExpense(BigDecimal value) {
    extraExpense = value;
  }

  public UUID getOperationId() {
    return operationId;
  }

  public void setOperationId(UUID value) {
    operationId = value;
  }
}
