package br.com.descomplicado.financas.financing;

import br.com.descomplicado.financas.account.AccountService;
import br.com.descomplicado.financas.category.CategoryService;
import br.com.descomplicado.financas.shared.BusinessException;
import br.com.descomplicado.financas.transaction.EntryKind;
import jakarta.validation.Valid;
import java.time.*;
import java.util.UUID;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/financiamentos")
public class FinancingController {
  private final FinancingService service;
  private final CategoryService categories;
  private final AccountService accounts;
  private final Clock clock;

  public FinancingController(
      FinancingService service, CategoryService categories, AccountService accounts, Clock clock) {
    this.service = service;
    this.categories = categories;
    this.accounts = accounts;
    this.clock = clock;
  }

  @GetMapping
  String list(Model m) {
    m.addAttribute("contracts", service.list());
    return "financing/list";
  }

  private void options(Model m) {
    m.addAttribute(
        "categories",
        categories.list().stream().filter(c -> c.kind() == EntryKind.EXPENSE).toList());
    m.addAttribute("accounts", accounts.list());
  }

  @GetMapping("/novo")
  String create(Model m) {
    var f = new FinancingForm();
    f.setFirstDueDate(LocalDate.now(clock));
    m.addAttribute("form", f);
    options(m);
    return "financing/form";
  }

  @PostMapping
  String create(
      @RequestParam UUID operationId,
      @Valid @ModelAttribute("form") FinancingForm f,
      BindingResult errors,
      Model m,
      RedirectAttributes r) {
    if (!errors.hasErrors())
      try {
        service.create(f);
      } catch (BusinessException e) {
        errors.reject("business", e.getMessage());
      }
    if (errors.hasErrors()) {
      options(m);
      return "financing/form";
    }
    r.addFlashAttribute(
        "success",
        "Contrato e parcelas previstos cadastrados. Confirme cada pagamento na tela de despesas.");
    return "redirect:/financiamentos";
  }

  @GetMapping("/{id}")
  String details(@PathVariable Long id, Model m) {
    m.addAttribute("contract", service.get(id));
    m.addAttribute("entries", service.installments(id));
    return "financing/details";
  }
}
