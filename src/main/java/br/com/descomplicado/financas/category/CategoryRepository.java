package br.com.descomplicado.financas.category;

import br.com.descomplicado.financas.transaction.EntryKind;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CategoryRepository extends JpaRepository<Category, Long> {
  @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
  @Query("select c from Category c where c.id=:id")
  java.util.Optional<Category> lock(Long id);

  @Query(
      "select count(c)>0 from Category c where lower(trim(c.name))=lower(trim(:name)) and"
          + " c.kind=:kind and (:id is null or c.id<>:id)")
  boolean duplicate(String name, EntryKind kind, Long id);
}
