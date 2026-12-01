package br.com.descomplicado.financas.category;

import br.com.descomplicado.financas.shared.*;
import br.com.descomplicado.financas.transaction.EntryRepository;
import java.util.*;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class CategoryService {
  private final CategoryRepository categories;
  private final EntryRepository entries;
  private final OperationGuard operations;

  public CategoryService(
      CategoryRepository categories, EntryRepository entries, OperationGuard operations) {
    this.categories = categories;
    this.entries = entries;
    this.operations = operations;
  }

  public List<CategoryView> list() {
    return categories.findAll(Sort.by("kind", "name")).stream()
        .map(
            c ->
                new CategoryView(
                    c.getId(), c.getName(), c.getKind(), c.getColor(), c.getIcon(), c.isActive()))
        .toList();
  }

  public CategoryForm form(Long id) {
    var c =
        categories
            .findById(id)
            .orElseThrow(() -> new BusinessException("Categoria não encontrada."));
    var f = new CategoryForm();
    f.setName(c.getName());
    f.setKind(c.getKind());
    f.setColor(c.getColor());
    f.setIcon(c.getIcon());
    f.setActive(c.isActive());
    f.setVersion(c.getVersion());
    return f;
  }

  @Transactional
  public void save(Long id, CategoryForm form) {
    if (!operations.claim(form.getOperationId(), "save-category:" + id)) return;
    if (categories.duplicate(form.getName(), form.getKind(), id))
      throw new BusinessException("Já existe uma categoria com esse nome e tipo.");
    if (id == null) {
      categories.save(new Category(form));
      return;
    }
    var c =
        categories.lock(id).orElseThrow(() -> new BusinessException("Categoria não encontrada."));
    if (!Objects.equals(c.getVersion(), form.getVersion()))
      throw new BusinessException(
          "Esta categoria foi alterada em outra janela. Reabra o cadastro.");
    if (c.getKind() != form.getKind() && entries.existsByCategoryId(id))
      throw new BusinessException(
          "O tipo de uma categoria utilizada não pode ser alterado. Crie outra categoria.");
    c.update(form);
  }
}
