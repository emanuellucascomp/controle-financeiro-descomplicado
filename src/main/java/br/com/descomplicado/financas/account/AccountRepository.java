package br.com.descomplicado.financas.account;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.*;

public interface AccountRepository extends JpaRepository<BankAccount, Long> {
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select a from BankAccount a where a.id=:id")
  Optional<BankAccount> lock(Long id);
}
