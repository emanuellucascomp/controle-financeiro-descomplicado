package br.com.descomplicado.financas.account;

import br.com.descomplicado.financas.shared.*;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.time.*;
import java.util.UUID;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/contas")
public class AccountController {
  private final AccountService service;
  private final Clock clock;

  public AccountController(AccountService service, Clock clock) {
    this.service = service;
    this.clock = clock;
  }

  @ModelAttribute("types")
  AccountType[] types() {
    return AccountType.values();
  }

  @GetMapping
  String list(Model model) {
    var accounts = service.list();
    model.addAttribute("accounts", accounts);
    model.addAttribute(
        "total", accounts.stream().map(AccountView::balance).reduce(Money.ZERO, BigDecimal::add));
    var reserved = accounts.stream().map(AccountView::reserved).reduce(Money.ZERO, BigDecimal::add);
    model.addAttribute("reserved", reserved);
    model.addAttribute(
        "free", accounts.stream().map(AccountView::free).reduce(Money.ZERO, BigDecimal::add));
    return "account/list";
  }

  @GetMapping("/nova")
  String create(Model model) {
    var f = new AccountForm();
    f.setOpeningDate(LocalDate.now(clock));
    model.addAttribute("form", f);
    model.addAttribute("openingLocked", false);
    return "account/form";
  }

  @GetMapping("/{id}/editar")
  String edit(@PathVariable Long id, Model model) {
    model.addAttribute("form", service.form(id));
    model.addAttribute("openingLocked", service.get(id).openingLocked());
    model.addAttribute("id", id);
    return "account/form";
  }

  @PostMapping({"", "/{id}"})
  String save(
      @PathVariable(required = false) Long id,
      @RequestParam UUID operationId,
      @Valid @ModelAttribute("form") AccountForm f,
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
      model.addAttribute("openingLocked", id != null && service.get(id).openingLocked());
      return "account/form";
    }
    redirect.addFlashAttribute("success", "Conta salva com sucesso.");
    return "redirect:/contas";
  }

  @GetMapping("/{id}/extrato")
  String statement(@PathVariable Long id, Model model) {
    model.addAttribute("account", service.get(id));
    model.addAttribute("movements", service.statement(id));
    return "account/statement";
  }

  @GetMapping("/{id}/ajuste")
  String adjustment(@PathVariable Long id, Model model) {
    var f = new AdjustmentForm();
    f.setDate(LocalDate.now(clock));
    model.addAttribute("form", f);
    model.addAttribute("account", service.get(id));
    return "account/adjustment";
  }

  @PostMapping("/{id}/ajuste")
  String adjust(
      @PathVariable Long id,
      @RequestParam UUID operationId,
      @Valid @ModelAttribute("form") AdjustmentForm f,
      BindingResult errors,
      Model model,
      RedirectAttributes redirect) {
    if (!errors.hasErrors())
      try {
        service.adjust(id, f);
      } catch (BusinessException e) {
        errors.reject("business", e.getMessage());
      }
    if (errors.hasErrors()) {
      model.addAttribute("account", service.get(id));
      return "account/adjustment";
    }
    redirect.addFlashAttribute("success", "Ajuste registrado no extrato.");
    return "redirect:/contas/" + id + "/extrato";
  }

  @PostMapping("/{id}/ajustes/{movementId}/estornar")
  String reverseAdjustment(
      @PathVariable Long id,
      @PathVariable Long movementId,
      @RequestParam UUID operationId,
      RedirectAttributes redirect) {
    service.reverseAdjustment(id, movementId, operationId);
    redirect.addFlashAttribute("success", "Ajuste estornado na data financeira original.");
    return "redirect:/contas/" + id + "/extrato";
  }

  @GetMapping("/transferencias")
  String transfers(Model model) {
    var f = new TransferForm();
    f.setDate(LocalDate.now(clock));
    model.addAttribute("form", f);
    transferOptions(model);
    return "account/transfers";
  }

  private void transferOptions(Model model) {
    model.addAttribute("accounts", service.list());
    model.addAttribute("transfers", service.transfers());
  }

  @PostMapping("/transferencias")
  String transfer(
      @RequestParam UUID operationId,
      @Valid @ModelAttribute("form") TransferForm f,
      BindingResult errors,
      Model model,
      RedirectAttributes redirect) {
    if (!errors.hasErrors())
      try {
        service.transfer(f);
      } catch (BusinessException e) {
        errors.reject("business", e.getMessage());
      }
    if (errors.hasErrors()) {
      transferOptions(model);
      return "account/transfers";
    }
    redirect.addFlashAttribute("success", "Transferência registrada sem gerar receita ou despesa.");
    return "redirect:/contas/transferencias";
  }

  @PostMapping("/transferencias/{id}/estornar")
  String reverseTransfer(
      @PathVariable Long id, @RequestParam UUID operationId, RedirectAttributes redirect) {
    service.reverseTransfer(id, operationId);
    redirect.addFlashAttribute("success", "Transferência estornada nas duas contas.");
    return "redirect:/contas/transferencias";
  }
}
