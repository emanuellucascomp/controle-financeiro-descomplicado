package br.com.descomplicado.financas.transaction;

import br.com.descomplicado.financas.account.AccountService;
import br.com.descomplicado.financas.category.CategoryService;
import br.com.descomplicado.financas.shared.BusinessException;
import jakarta.validation.Valid;
import java.time.*;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/{section:receitas|despesas}")
public class EntryController {
  private final EntryService service;
  private final CategoryService categories;
  private final AccountService accounts;
  private final Clock clock;

  public EntryController(
      EntryService service, CategoryService categories, AccountService accounts, Clock clock) {
    this.service = service;
    this.categories = categories;
    this.accounts = accounts;
    this.clock = clock;
  }

  private EntryKind kind(String section) {
    return "receitas".equals(section) ? EntryKind.INCOME : EntryKind.EXPENSE;
  }

  @ModelAttribute
  void context(@PathVariable String section, Model model) {
    model.addAttribute("section", section);
    model.addAttribute("income", kind(section) == EntryKind.INCOME);
    model.addAttribute("kind", kind(section));
    model.addAttribute("paymentMethods", PaymentMethod.values());
    model.addAttribute("statuses", EntryStatus.values());
  }

  private void options(String section, Model model) {
    model.addAttribute(
        "categories", categories.list().stream().filter(c -> c.kind() == kind(section)).toList());
    model.addAttribute("accounts", accounts.list());
  }

  @GetMapping
  String list(
      @PathVariable String section,
      @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month,
      @RequestParam(required = false) Long categoryId,
      @RequestParam(required = false) Long accountId,
      @RequestParam(required = false) EntryStatus status,
      Model model) {
    var selected = month == null ? YearMonth.now(clock) : month;
    options(section, model);
    model.addAttribute("month", selected);
    model.addAttribute("categoryId", categoryId);
    model.addAttribute("accountId", accountId);
    model.addAttribute("status", status);
    model.addAttribute(
        "entries", service.list(kind(section), selected, categoryId, accountId, status));
    return "transaction/list";
  }

  @GetMapping("/novo")
  String create(@PathVariable String section, Model model) {
    var f = new EntryForm();
    f.setDueDate(LocalDate.now(clock));
    f.setCompetence(YearMonth.now(clock));
    model.addAttribute("form", f);
    options(section, model);
    return "transaction/form";
  }

  @GetMapping("/{id}/editar")
  String edit(@PathVariable String section, @PathVariable Long id, Model model) {
    model.addAttribute("form", service.form(id, kind(section)));
    model.addAttribute("id", id);
    options(section, model);
    return "transaction/form";
  }

  @GetMapping("/{id}")
  String details(@PathVariable String section, @PathVariable Long id, Model model) {
    model.addAttribute("entry", service.get(id, kind(section)));
    return "transaction/details";
  }

  @PostMapping({"", "/{id}"})
  String save(
      @PathVariable String section,
      @PathVariable(required = false) Long id,
      @RequestParam UUID operationId,
      @Valid @ModelAttribute("form") EntryForm f,
      BindingResult errors,
      Model model,
      RedirectAttributes redirect) {
    if (!errors.hasErrors())
      try {
        service.save(id, kind(section), f);
      } catch (BusinessException e) {
        errors.reject("business", e.getMessage());
      }
    if (errors.hasErrors()) {
      options(section, model);
      model.addAttribute("id", id);
      return "transaction/form";
    }
    redirect.addFlashAttribute(
        "success",
        "Lançamento salvo como previsto. Confirme a realização quando o dinheiro movimentar a"
            + " conta.");
    return "redirect:/" + section;
  }

  @GetMapping("/{id}/realizar")
  String settlement(@PathVariable String section, @PathVariable Long id, Model model) {
    var e = service.get(id, kind(section));
    if (e.status() != EntryStatus.PENDING)
      throw new BusinessException("Este lançamento não está pendente.");
    var f = new SettlementForm();
    f.setAmount(e.expectedAmount());
    f.setDate(LocalDate.now(clock));
    model.addAttribute("form", f);
    model.addAttribute("entry", e);
    return "transaction/settlement";
  }

  @PostMapping("/{id}/realizar")
  String settle(
      @PathVariable String section,
      @PathVariable Long id,
      @RequestParam UUID operationId,
      @Valid @ModelAttribute("form") SettlementForm f,
      BindingResult errors,
      Model model,
      RedirectAttributes redirect) {
    if (!errors.hasErrors())
      try {
        service.settle(id, kind(section), f);
      } catch (BusinessException e) {
        errors.reject("business", e.getMessage());
      }
    if (errors.hasErrors()) {
      model.addAttribute("entry", service.get(id, kind(section)));
      return "transaction/settlement";
    }
    redirect.addFlashAttribute(
        "success",
        kind(section) == EntryKind.INCOME
            ? "Recebimento confirmado e saldo atualizado."
            : "Pagamento confirmado e saldo atualizado.");
    return "redirect:/" + section + "/" + id;
  }

  @PostMapping("/{id}/estornar")
  String reverse(
      @PathVariable String section,
      @PathVariable Long id,
      @RequestParam UUID operationId,
      RedirectAttributes redirect) {
    service.reverse(id, kind(section), operationId);
    redirect.addFlashAttribute(
        "success",
        "Estorno registrado na data financeira original. O lançamento voltou a ficar pendente.");
    return "redirect:/" + section + "/" + id;
  }

  @PostMapping("/{id}/cancelar")
  String cancel(
      @PathVariable String section,
      @PathVariable Long id,
      @RequestParam UUID operationId,
      RedirectAttributes redirect) {
    service.cancel(id, kind(section), operationId);
    redirect.addFlashAttribute("success", "Lançamento cancelado. O histórico foi preservado.");
    return "redirect:/" + section;
  }

  @PostMapping("/{id}/excluir")
  String delete(
      @PathVariable String section,
      @PathVariable Long id,
      @RequestParam UUID operationId,
      RedirectAttributes redirect) {
    service.delete(id, kind(section), operationId);
    redirect.addFlashAttribute("success", "Lançamento sem movimentação financeira excluído.");
    return "redirect:/" + section;
  }
}
