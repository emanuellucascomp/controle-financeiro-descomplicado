package br.com.descomplicado.financas.category;

import br.com.descomplicado.financas.shared.BusinessException;
import br.com.descomplicado.financas.transaction.EntryKind;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/categorias")
public class CategoryController {
  private final CategoryService service;

  public CategoryController(CategoryService service) {
    this.service = service;
  }

  @ModelAttribute("kinds")
  EntryKind[] kinds() {
    return EntryKind.values();
  }

  @GetMapping
  String list(Model model) {
    model.addAttribute("categories", service.list());
    return "category/list";
  }

  @GetMapping("/nova")
  String create(Model model) {
    model.addAttribute("form", new CategoryForm());
    return "category/form";
  }

  @GetMapping("/{id}/editar")
  String edit(@PathVariable Long id, Model model) {
    model.addAttribute("form", service.form(id));
    model.addAttribute("id", id);
    return "category/form";
  }

  @PostMapping({"", "/{id}"})
  String save(
      @PathVariable(required = false) Long id,
      @RequestParam UUID operationId,
      @Valid @ModelAttribute("form") CategoryForm form,
      BindingResult errors,
      Model model,
      RedirectAttributes redirect) {
    if (!errors.hasErrors())
      try {
        service.save(id, form);
      } catch (BusinessException e) {
        errors.reject("business", e.getMessage());
      }
    if (errors.hasErrors()) {
      model.addAttribute("id", id);
      return "category/form";
    }
    redirect.addFlashAttribute(
        "success", "Categoria salva. Categorias inativas preservam os lançamentos existentes.");
    return "redirect:/categorias";
  }
}
