package br.com.descomplicado.financas.creditcard;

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
@RequestMapping("/cartoes")
public class CardController {
  private final CardService service;
  private final CategoryService categories;
  private final AccountService accounts;
  private final Clock clock;

  public CardController(
      CardService service, CategoryService categories, AccountService accounts, Clock clock) {
    this.service = service;
    this.categories = categories;
    this.accounts = accounts;
    this.clock = clock;
  }

  @GetMapping
  String list(Model m) {
    m.addAttribute("cards", service.list());
    m.addAttribute("invoices", service.invoices());
    return "creditcard/list";
  }

  @GetMapping("/novo")
  String create(Model m) {
    m.addAttribute("form", new CardForm());
    return "creditcard/form";
  }

  @GetMapping("/{id}/editar")
  String edit(@PathVariable Long id, Model m) {
    m.addAttribute("id", id);
    m.addAttribute("form", service.form(id));
    return "creditcard/form";
  }

  @PostMapping({"", "/{id}"})
  String save(
      @PathVariable(required = false) Long id,
      @RequestParam UUID operationId,
      @Valid @ModelAttribute("form") CardForm f,
      BindingResult errors,
      Model m,
      RedirectAttributes r) {
    if (!errors.hasErrors())
      try {
        service.save(id, f);
      } catch (BusinessException e) {
        errors.reject("business", e.getMessage());
      }
    if (errors.hasErrors()) {
      m.addAttribute("id", id);
      return "creditcard/form";
    }
    r.addFlashAttribute("success", "Cartão salvo.");
    return "redirect:/cartoes";
  }

  private void detailModel(Long id, Model m) {
    m.addAttribute("card", service.get(id));
    m.addAttribute("purchases", service.purchases(id));
    m.addAttribute(
        "invoices", service.invoices().stream().filter(i -> i.cardId().equals(id)).toList());
  }

  @GetMapping("/{id}")
  String detail(@PathVariable Long id, Model m) {
    detailModel(id, m);
    m.addAttribute("cancelForm", new CancellationForm());
    return "creditcard/details";
  }

  private void purchaseOptions(Long id, Model m) {
    m.addAttribute("card", service.get(id));
    m.addAttribute(
        "categories",
        categories.list().stream().filter(c -> c.kind() == EntryKind.EXPENSE).toList());
  }

  @GetMapping("/{id}/compras/nova")
  String purchase(@PathVariable Long id, Model m) {
    var f = new PurchaseForm();
    f.setPurchaseDate(LocalDate.now(clock));
    m.addAttribute("form", f);
    purchaseOptions(id, m);
    return "creditcard/purchase";
  }

  @PostMapping("/{id}/compras")
  String purchase(
      @PathVariable Long id,
      @RequestParam UUID operationId,
      @Valid @ModelAttribute("form") PurchaseForm f,
      BindingResult errors,
      Model m,
      RedirectAttributes r) {
    if (!errors.hasErrors())
      try {
        service.purchase(id, f);
      } catch (BusinessException e) {
        errors.reject("business", e.getMessage());
      }
    if (errors.hasErrors()) {
      purchaseOptions(id, m);
      return "creditcard/purchase";
    }
    r.addFlashAttribute(
        "success", "Compra registrada por competência. O saldo bancário não foi movimentado.");
    return "redirect:/cartoes/" + id;
  }

  @PostMapping("/{id}/compras/{purchaseId}/cancelar")
  String cancel(
      @PathVariable Long id,
      @PathVariable Long purchaseId,
      @RequestParam UUID operationId,
      @Valid @ModelAttribute("cancelForm") CancellationForm f,
      BindingResult errors,
      Model m,
      RedirectAttributes r) {
    if (!errors.hasErrors())
      try {
        service.cancelPurchase(id, purchaseId, f);
      } catch (BusinessException e) {
        errors.reject("business", e.getMessage());
      }
    if (errors.hasErrors()) {
      detailModel(id, m);
      m.addAttribute("cancelPurchaseId", purchaseId);
      return "creditcard/details";
    }
    r.addFlashAttribute(
        "success", "Compra cancelada como correção. Histórico e justificativa preservados.");
    return "redirect:/cartoes/" + id;
  }

  private void invoiceModel(Long invoiceId, Model m) {
    m.addAttribute("invoice", service.invoice(invoiceId));
    m.addAttribute("charges", service.invoiceCharges(invoiceId));
    m.addAttribute("accounts", accounts.list());
  }

  @GetMapping("/faturas/{invoiceId}")
  String invoice(@PathVariable Long invoiceId, Model m) {
    invoiceModel(invoiceId, m);
    var f = new InvoicePaymentForm();
    f.setDate(LocalDate.now(clock));
    m.addAttribute("form", f);
    return "creditcard/invoice";
  }

  @PostMapping("/faturas/{invoiceId}/quitar")
  String pay(
      @PathVariable Long invoiceId,
      @RequestParam UUID operationId,
      @Valid @ModelAttribute("form") InvoicePaymentForm f,
      BindingResult errors,
      Model m,
      RedirectAttributes r) {
    if (!errors.hasErrors())
      try {
        service.pay(invoiceId, f);
      } catch (BusinessException e) {
        errors.reject("business", e.getMessage());
      }
    if (errors.hasErrors()) {
      invoiceModel(invoiceId, m);
      return "creditcard/invoice";
    }
    r.addFlashAttribute(
        "success",
        "Fatura quitada integralmente. Apenas o caixa foi movimentado; o consumo não foi"
            + " duplicado.");
    return "redirect:/cartoes/faturas/" + invoiceId;
  }

  @PostMapping("/faturas/{invoiceId}/estornar")
  String reverse(
      @PathVariable Long invoiceId, @RequestParam UUID operationId, RedirectAttributes r) {
    service.reverse(invoiceId, operationId);
    r.addFlashAttribute(
        "success", "Quitação estornada na data original. A fatura voltou a ficar pendente.");
    return "redirect:/cartoes/faturas/" + invoiceId;
  }
}
