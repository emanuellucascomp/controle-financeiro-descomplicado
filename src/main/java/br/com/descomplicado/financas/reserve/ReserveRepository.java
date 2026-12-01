package br.com.descomplicado.financas.reserve;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface ReserveRepository extends JpaRepository<ReserveGoal, Long> {
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select r from ReserveGoal r where r.id=:id")
  Optional<ReserveGoal> lock(Long id);

  @EntityGraph(attributePaths = "account")
  List<ReserveGoal> findAllByOrderByNameAscIdAsc();

  @Query(
      "select count(r)>0 from ReserveGoal r where r.account.id=:accountId and"
          + " lower(trim(r.name))=lower(trim(:name)) and (:id is null or r.id<>:id)")
  boolean duplicate(String name, Long accountId, Long id);
}
