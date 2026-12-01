package br.com.descomplicado.financas.shared;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class OperationGuardTest {
  @Test
  void retryWithSameKeyAndActionIsRecognizedAndReuseForAnotherActionRejected() {
    var jdbc = mock(JdbcTemplate.class);
    var guard = new OperationGuard(jdbc);
    var token = UUID.randomUUID();
    when(jdbc.update(anyString(), eq(token), eq("transfer"))).thenReturn(1, 0);
    when(jdbc.queryForObject(anyString(), eq(String.class), eq(token))).thenReturn("transfer");
    assertTrue(guard.claim(token, "transfer"));
    assertFalse(guard.claim(token, "transfer"));
    assertThrows(BusinessException.class, () -> guard.claim(token, "another-action"));
  }
}
