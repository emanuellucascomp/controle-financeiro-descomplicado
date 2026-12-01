package br.com.descomplicado.financas.shared;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.stereotype.Component;

@Component("display")
public class DisplayFormats {
  public String money(BigDecimal value) {
    return NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR"))
        .format(value == null ? Money.ZERO : value);
  }

  public String date(LocalDate value) {
    return value == null ? "—" : value.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
  }

  public String token() {
    return java.util.UUID.randomUUID().toString();
  }
}
