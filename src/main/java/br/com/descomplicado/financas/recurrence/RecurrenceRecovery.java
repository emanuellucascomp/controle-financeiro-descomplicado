package br.com.descomplicado.financas.recurrence;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.Component;

@Component
@EnableScheduling
public class RecurrenceRecovery {
  private static final org.slf4j.Logger LOG =
      org.slf4j.LoggerFactory.getLogger(RecurrenceRecovery.class);
  private final RecurrenceRepository rules;
  private final RecurrenceService service;

  public RecurrenceRecovery(RecurrenceRepository rules, RecurrenceService service) {
    this.rules = rules;
    this.service = service;
  }

  @EventListener(ApplicationReadyEvent.class)
  @Scheduled(cron = "0 5 0 * * *", zone = "America/Fortaleza")
  public void recover() {
    for (var id : rules.activeIds())
      try {
        service.recover(id);
      } catch (RuntimeException e) {
        LOG.warn(
            "Recuperação de recorrência pendente. Regra: {}; tipo: {}. Confira a tela de"
                + " recorrências.",
            id,
            e.getClass().getSimpleName());
      }
  }
}
