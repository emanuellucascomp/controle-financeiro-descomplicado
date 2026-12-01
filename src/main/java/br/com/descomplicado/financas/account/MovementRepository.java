package br.com.descomplicado.financas.account;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.*;

public interface MovementRepository extends JpaRepository<AccountMovement, Long> {
  @Query("select distinct m.entry.id from AccountMovement m where m.entry.id in :entryIds")
  java.util.Set<Long> entryIdsWithHistory(java.util.Collection<Long> entryIds);

  @Query(
      "select coalesce(sum(m.amount),0) from AccountMovement m where m.account.id=:accountId and"
          + " m.financialDate<=:date")
  BigDecimal total(Long accountId, LocalDate date);

  List<AccountMovement> findByAccountIdOrderByFinancialDateAscIdAsc(Long accountId);

  @Query(
      "select m from AccountMovement m where m.entry.id=:entryId and m.reversalOf is null and not"
          + " exists(select r.id from AccountMovement r where r.reversalOf=m)")
  List<AccountMovement> unreversedEntry(Long entryId);

  @Query(
      "select m from AccountMovement m where m.transfer.id=:transferId and m.reversalOf is null and"
          + " not exists(select r.id from AccountMovement r where r.reversalOf=m)")
  List<AccountMovement> unreversedTransfer(Long transferId);

  @Query(
      value =
          "select m.* from account_movement m join financial_entry e on e.id=m.entry_id where"
              + " m.account_id=:accountId and m.kind='INCOME' and e.status='COMPLETED' and not"
              + " exists(select 1 from account_movement r where r.reversal_of=m.id) and not"
              + " exists(select 1 from reserve_movement a where a.source_movement_id=m.id) order by"
              + " m.financial_date desc,m.id desc",
      nativeQuery = true)
  List<AccountMovement> eligibleReserveYields(Long accountId);

  @Query(
      value =
          "select m.* from account_movement m join financial_entry e on e.id=m.entry_id where"
              + " m.id=:movementId and m.account_id=:accountId and m.kind='INCOME' and"
              + " e.status='COMPLETED' and not exists(select 1 from account_movement r where"
              + " r.reversal_of=m.id) and not exists(select 1 from reserve_movement a where"
              + " a.source_movement_id=m.id)",
      nativeQuery = true)
  java.util.Optional<AccountMovement> eligibleReserveYield(Long movementId, Long accountId);

  @Query(
      value =
          "select exists(select 1 from reserve_movement a where a.source_movement_id=:movementId"
              + " and not exists(select 1 from reserve_movement r where r.reversal_of=a.id))",
      nativeQuery = true)
  boolean hasActiveReserveYield(Long movementId);

  @EntityGraph(attributePaths = {"account", "reversalOf"})
  @Query(
      "select m from AccountMovement m where m.financialDate between :start and :end and"
          + " (:accountId is null or m.account.id=:accountId) order by m.financialDate,m.id")
  List<AccountMovement> forReport(LocalDate start, LocalDate end, Long accountId);

  boolean existsByAccountId(Long accountId);

  boolean existsByEntryId(Long entryId);

  boolean existsByReversalOfId(Long movementId);

  @Query(
      "select m from AccountMovement m where m.invoice.id=:invoiceId and m.reversalOf is null and"
          + " not exists(select r.id from AccountMovement r where r.reversalOf=m)")
  List<AccountMovement> unreversedInvoice(Long invoiceId);
}
