package br.com.descomplicado.financas.creditcard;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface CardRepository extends JpaRepository<CreditCard, Long> {
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select e from CreditCard e where e.id=:id")
  Optional<CreditCard> lock(Long id);

  boolean existsByIdAndActiveTrue(Long id);
}
