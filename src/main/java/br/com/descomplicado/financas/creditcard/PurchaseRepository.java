package br.com.descomplicado.financas.creditcard;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface PurchaseRepository extends JpaRepository<CardPurchase, Long> {
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select e from CardPurchase e where e.id=:id")
  Optional<CardPurchase> lock(Long id);

  @EntityGraph(attributePaths = {"card", "category"})
  List<CardPurchase> findByCardIdOrderByPurchaseDateDescIdDesc(Long cardId);
}
