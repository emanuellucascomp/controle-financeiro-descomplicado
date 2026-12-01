package br.com.descomplicado.financas.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TimeConfig {
  @Bean
  Clock financialClock() {
    return Clock.system(ZoneId.of("America/Fortaleza"));
  }
}
