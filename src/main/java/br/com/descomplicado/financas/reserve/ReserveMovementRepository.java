package br.com.descomplicado.financas.reserve;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface ReserveMovementRepository extends JpaRepository<ReserveMovement, Long> {
  @Query(
      "select coalesce(sum(m.amount),0) from ReserveMovement m where m.reserve.id=:reserveId and"
          + " m.financialDate<=:date")
  BigDecimal balance(Long reserveId, LocalDate date);

  @Query(
      "select coalesce(sum(m.amount),0) from ReserveMovement m where m.account.id=:accountId and"
          + " m.financialDate<=:date")
  BigDecimal reservedOnAccount(Long accountId, LocalDate date);

  @Query("select coalesce(sum(m.amount),0) from ReserveMovement m where m.financialDate<=:date")
  BigDecimal total(LocalDate date);

  @EntityGraph(attributePaths = {"sourceMovement", "reversalOf"})
  List<ReserveMovement> findByReserveIdOrderByFinancialDateAscIdAsc(Long reserveId);

  boolean existsByReserveId(Long reserveId);

  boolean existsByAccountId(Long accountId);

  boolean existsByReversalOfId(Long id);
}
