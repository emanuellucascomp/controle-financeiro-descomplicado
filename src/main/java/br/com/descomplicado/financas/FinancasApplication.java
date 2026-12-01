package br.com.descomplicado.financas;

import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;

@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class FinancasApplication {
  public static void main(String[] args) {
    TimeZone.setDefault(TimeZone.getTimeZone("America/Fortaleza"));
    SpringApplication.run(FinancasApplication.class, args);
  }
}
