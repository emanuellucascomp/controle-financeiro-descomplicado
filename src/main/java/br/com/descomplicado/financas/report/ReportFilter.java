package br.com.descomplicado.financas.report;

import jakarta.validation.constraints.*;
import java.time.YearMonth;
import org.springframework.format.annotation.DateTimeFormat;

public class ReportFilter {
  @NotNull
  @DateTimeFormat(pattern = "yyyy-MM")
  private YearMonth fromMonth;

  @NotNull
  @DateTimeFormat(pattern = "yyyy-MM")
  private YearMonth toMonth;

  @Positive private Long categoryId;
  @Positive private Long accountId;

  public YearMonth getFromMonth() {
    return fromMonth;
  }

  public void setFromMonth(YearMonth value) {
    fromMonth = value;
  }

  public YearMonth getToMonth() {
    return toMonth;
  }

  public void setToMonth(YearMonth value) {
    toMonth = value;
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
}
