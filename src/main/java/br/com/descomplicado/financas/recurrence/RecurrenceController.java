package br.com.descomplicado.financas.recurrence;

import br.com.descomplicado.financas.account.AccountService;
import br.com.descomplicado.financas.category.CategoryService;
import br.com.descomplicado.financas.shared.BusinessException;
import br.com.descomplicado.financas.transaction.*;
import jakarta.validation.Valid;
import java.time.*;
import java.util.UUID;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/recorrencias")
public class RecurrenceController {
  private final RecurrenceService service;
  private final CategoryService categories;
  private final AccountService accounts;
  private final Clock clock;

  public RecurrenceController(
      RecurrenceService service, CategoryService categories, AccountService accounts, Clock clock) {
    this.service = service;
    this.categories = categories;
    this.accounts = accounts;
    this.clock = clock;
  }

  @GetMapping
  String list(Model model) {
    model.addAttribute("rules", service.list());
    model.addAttribute("horizon", YearMonth.now(clock).plusMonths(11));
    return "recurrence/list";
  }

  private void options(Model model) {
    model.addAttribute("categories", categories.list());
    model.addAttribute("accounts", accounts.list());
    model.addAttribute("kinds", EntryKind.values());
    model.addAttribute("paymentMethods", PaymentMethod.values());
  }

  @GetMapping("/nova")
  String create(Model model) {
    var f = new RecurrenceForm();
    f.setStartMonth(YearMonth.now(clock));
    f.setDueDay(LocalDate.now(clock).getDayOfMonth());
    model.addAttribute("form", f);
    options(model);
    return "recurrence/form";
  }

  @GetMapping("/{id}/editar")
  String edit(@PathVariable Long id, Model model) {
    model.addAttribute("form", service.form(id));
    model.addAttribute("id", id);
    options(model);
    return "recurrence/form";
  }

  @PostMapping({"", "/{id}"})
  String save(
      @PathVariable(required = false) Long id,
      @RequestParam UUID operationId,
      @Valid @ModelAttribute("form") RecurrenceForm f,
      BindingResult errors,
      Model model,
      RedirectAttributes redirect) {
    if (!errors.hasErrors())
      try {
        service.save(id, f);
      } catch (BusinessException e) {
        errors.reject("business", e.getMessage());
      }
    if (errors.hasErrors()) {
      model.addAttribute("id", id);
      options(model);
      return "recurrence/form";
    }
    redirect.addFlashAttribute(
        "success",
        "Recorrência salva. Previsões existentes foram preservadas; novas ocorrências foram geradas"
            + " no horizonte de 12 meses.");
    return "redirect:/recorrencias";
  }

  @PostMapping("/{id}/encerrar")
  String stop(@PathVariable Long id, @RequestParam UUID operationId, RedirectAttributes redirect) {
    service.stop(id, operationId);
    redirect.addFlashAttribute(
        "success",
        "Recorrência encerrada. As previsões já geradas foram preservadas; cancele individualmente"
            + " as que não ocorrerão.");
    return "redirect:/recorrencias";
  }

  @PostMapping("/{id}/gerar")
  String generate(
      @PathVariable Long id, @RequestParam UUID operationId, RedirectAttributes redirect) {
    int count = service.generate(id, operationId);
    redirect.addFlashAttribute(
        "success", count + " nova(s) previsão(ões). Nenhum saldo foi movimentado.");
    return "redirect:/recorrencias";
  }
}
