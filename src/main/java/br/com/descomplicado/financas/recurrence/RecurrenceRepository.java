package br.com.descomplicado.financas.recurrence;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface RecurrenceRepository extends JpaRepository<RecurrenceRule, Long> {
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select r from RecurrenceRule r where r.id=:id")
  Optional<RecurrenceRule> lock(Long id);

  @Query("select r.id from RecurrenceRule r where r.active=true order by r.id")
  List<Long> activeIds();

  @EntityGraph(attributePaths = {"category", "account"})
  List<RecurrenceRule> findAllByOrderByIdAsc();
}
