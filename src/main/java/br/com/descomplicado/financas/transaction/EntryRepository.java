package br.com.descomplicado.financas.transaction;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.*;

public interface EntryRepository
    extends JpaRepository<FinancialEntry, Long>, JpaSpecificationExecutor<FinancialEntry> {
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select e from FinancialEntry e where e.id=:id")
  Optional<FinancialEntry> lock(Long id);

  @EntityGraph(attributePaths = {"account", "category"})
  List<FinancialEntry> findAll(Specification<FinancialEntry> spec, Sort sort);

  @EntityGraph(attributePaths = {"account", "category"})
  List<FinancialEntry> findAll();

  @Query(
      value =
          "select exists(select 1 from financial_entry where category_id=:id) or exists(select 1"
              + " from recurrence_rule where category_id=:id) or exists(select 1 from card_purchase"
              + " where category_id=:id)",
      nativeQuery = true)
  boolean existsByCategoryId(Long id);

  boolean existsByAccountId(Long id);

  List<FinancialEntry> findByFinancingIdOrderByInstallmentNumberAsc(Long financingId);

  boolean existsByRecurrenceIdAndRecurrenceMonth(Long recurrenceId, java.time.LocalDate month);
}
