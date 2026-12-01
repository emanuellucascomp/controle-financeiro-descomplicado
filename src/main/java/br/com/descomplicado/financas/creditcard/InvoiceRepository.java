package br.com.descomplicado.financas.creditcard;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface InvoiceRepository extends JpaRepository<CardInvoice, Long> {
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select e from CardInvoice e where e.id=:id")
  Optional<CardInvoice> lock(Long id);

  Optional<CardInvoice> findByCardIdAndMonth(Long cardId, java.time.LocalDate month);

  @Query("select i.card.id from CardInvoice i where i.id=:id")
  Optional<Long> cardId(Long id);

  boolean existsByCardId(Long cardId);

  @EntityGraph(attributePaths = "card")
  List<CardInvoice> findAllByOrderByMonthDescIdDesc();
}
