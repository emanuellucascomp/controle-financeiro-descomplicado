package br.com.descomplicado.financas.account;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.*;

public interface TransferRepository extends JpaRepository<AccountTransfer, Long> {
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select t from AccountTransfer t where t.id=:id")
  Optional<AccountTransfer> lock(Long id);

  @EntityGraph(attributePaths = {"source", "destination"})
  List<AccountTransfer> findAll(Sort sort);
}
