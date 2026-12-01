package br.com.descomplicado.financas.shared;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
public class OperationGuard {
  private final JdbcTemplate jdbc;

  public OperationGuard(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Transactional(propagation = Propagation.MANDATORY)
  public boolean claim(UUID id, String action) {
    if (id == null) throw new BusinessException("Reabra o formulário e tente novamente.");
    int inserted =
        jdbc.update(
            "INSERT INTO financial_operation(id, action) VALUES (?, ?) ON CONFLICT DO NOTHING",
            id,
            action);
    if (inserted == 1) return true;
    String previous =
        jdbc.queryForObject(
            "SELECT action FROM financial_operation WHERE id = ?", String.class, id);
    if (!action.equals(previous))
      throw new BusinessException("Esta chave já pertence a outra operação. Reabra o formulário.");
    return false;
  }
}
