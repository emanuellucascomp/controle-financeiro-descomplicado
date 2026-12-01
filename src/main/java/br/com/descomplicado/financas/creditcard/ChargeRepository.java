package br.com.descomplicado.financas.creditcard;

import java.math.BigDecimal;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface ChargeRepository extends JpaRepository<CardCharge, Long> {
  @EntityGraph(attributePaths = {"purchase", "purchase.category", "invoice", "invoice.card"})
  List<CardCharge> findAll();

  @EntityGraph(attributePaths = {"purchase", "purchase.category", "invoice"})
  List<CardCharge> findByInvoiceIdOrderByPositionAscIdAsc(Long invoiceId);

  List<CardCharge> findByPurchaseIdOrderByPositionAsc(Long purchaseId);

  @EntityGraph(attributePaths = {"purchase", "purchase.category", "invoice", "invoice.card"})
  @Query(
      "select c from CardCharge c where c.invoice.month between :start and :end and (:categoryId is"
          + " null or c.purchase.category.id=:categoryId) order by c.invoice.month,c.id")
  List<CardCharge> forReport(java.time.LocalDate start, java.time.LocalDate end, Long categoryId);

  @Query(
      "select coalesce(sum(c.amount),0) from CardCharge c where c.invoice.id=:invoiceId and"
          + " c.purchase.cancelled=false")
  BigDecimal total(Long invoiceId);

  @Query(
      "select coalesce(sum(c.amount),0) from CardCharge c where c.invoice.card.id=:cardId and"
          + " c.invoice.paidAmount is null and c.purchase.cancelled=false")
  BigDecimal committed(Long cardId);
}
