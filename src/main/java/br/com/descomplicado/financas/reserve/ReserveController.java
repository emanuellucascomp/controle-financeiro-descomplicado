package br.com.descomplicado.financas.reserve;

import br.com.descomplicado.financas.account.AccountService;
import br.com.descomplicado.financas.shared.BusinessException;
import jakarta.validation.Valid;
import java.time.*;
import java.util.UUID;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/reservas")
public class ReserveController {
  private final ReserveService service;
  private final AccountService accounts;
  private final Clock clock;

  public ReserveController(ReserveService service, AccountService accounts, Clock clock) {
    this.service = service;
    this.accounts = accounts;
    this.clock = clock;
  }

  @GetMapping
  String list(Model m) {
    m.addAttribute("reserves", service.list());
    m.addAttribute("position", service.position(LocalDate.now(clock)));
    m.addAttribute("accounts", accounts.list());
    return "reserve/list";
  }

  @GetMapping("/nova")
  String create(Model m) {
    m.addAttribute("form", new ReserveForm());
    m.addAttribute("accounts", accounts.list());
    m.addAttribute("accountLocked", false);
    return "reserve/form";
  }

  @GetMapping("/{id}/editar")
  String edit(@PathVariable Long id, Model m) {
    m.addAttribute("id", id);
    m.addAttribute("form", service.form(id));
    m.addAttribute("accounts", accounts.list());
    m.addAttribute("accountLocked", service.get(id).hasHistory());
    return "reserve/form";
  }

  @PostMapping({"", "/{id}"})
  String save(
      @PathVariable(required = false) Long id,
      @RequestParam UUID operationId,
      @Valid @ModelAttribute("form") ReserveForm f,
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
      m.addAttribute("accounts", accounts.list());
      m.addAttribute("accountLocked", id != null && service.get(id).hasHistory());
      return "reserve/form";
    }
    r.addFlashAttribute(
        "success",
        "Meta salva. O patrimônio bancário permanece o mesmo; aloque valores para formar a"
            + " reserva.");
    return "redirect:/reservas";
  }

  private void detail(Long id, Model m) {
    var goal = service.get(id);
    m.addAttribute("reserve", goal);
    m.addAttribute("account", accounts.get(goal.accountId()));
    m.addAttribute("history", service.history(id));
  }

  @GetMapping("/{id}")
  String details(@PathVariable Long id, Model m) {
    detail(id, m);
    return "reserve/details";
  }

  @GetMapping("/{id}/{action:alocar|liberar}")
  String allocation(@PathVariable Long id, @PathVariable String action, Model m) {
    detail(id, m);
    m.addAttribute("action", action);
    var form = new AllocationForm();
    form.setVersion(((ReserveService.GoalView) m.getAttribute("reserve")).version());
    m.addAttribute("form", form);
    return "reserve/allocation";
  }

  @PostMapping("/{id}/{action:alocar|liberar}")
  String allocation(
      @PathVariable Long id,
      @PathVariable String action,
      @RequestParam UUID operationId,
      @Valid @ModelAttribute("form") AllocationForm f,
      BindingResult errors,
      Model m,
      RedirectAttributes r) {
    if (!errors.hasErrors())
      try {
        if (action.equals("alocar")) service.allocate(id, f);
        else service.release(id, f);
      } catch (BusinessException e) {
        errors.reject("business", e.getMessage());
      }
    if (errors.hasErrors()) {
      detail(id, m);
      m.addAttribute("action", action);
      return "reserve/allocation";
    }
    r.addFlashAttribute(
        "success",
        action.equals("alocar")
            ? "Valor reservado dentro do saldo existente. Nenhuma despesa ou débito bancário foi"
                + " criado."
            : "Valor liberado para uso. Nenhuma receita ou crédito bancário foi criado.");
    return "redirect:/reservas/" + id;
  }

  @GetMapping("/{id}/rendimentos")
  String yieldForm(@PathVariable Long id, Model m) {
    detail(id, m);
    m.addAttribute("candidates", service.yields(id));
    var form = new YieldForm();
    form.setVersion(((ReserveService.GoalView) m.getAttribute("reserve")).version());
    m.addAttribute("form", form);
    return "reserve/yield";
  }

  @PostMapping("/{id}/rendimentos")
  String linkYield(
      @PathVariable Long id,
      @RequestParam UUID operationId,
      @Valid @ModelAttribute("form") YieldForm f,
      BindingResult errors,
      Model m,
      RedirectAttributes r) {
    if (!errors.hasErrors())
      try {
        service.linkYield(id, f);
      } catch (BusinessException e) {
        errors.reject("business", e.getMessage());
      }
    if (errors.hasErrors()) {
      detail(id, m);
      m.addAttribute("candidates", service.yields(id));
      return "reserve/yield";
    }
    r.addFlashAttribute(
        "success",
        "Rendimento recebido vinculado e reservado. A receita e o saldo não foram duplicados.");
    return "redirect:/reservas/" + id;
  }

  private void reversalModel(Long id, Long movementId, Model m) {
    detail(id, m);
    var movement =
        service.history(id).stream()
            .filter(v -> v.id().equals(movementId) && v.reversible())
            .findFirst()
            .orElseThrow(
                () -> new BusinessException("Escolha um registro original ainda não estornado."));
    m.addAttribute("movement", movement);
  }

  @GetMapping("/{id}/movimentos/{movementId}/estornar")
  String reversal(@PathVariable Long id, @PathVariable Long movementId, Model m) {
    reversalModel(id, movementId, m);
    m.addAttribute("form", new ReserveReversalForm());
    return "reserve/reversal";
  }

  @PostMapping("/{id}/movimentos/{movementId}/estornar")
  String reversal(
      @PathVariable Long id,
      @PathVariable Long movementId,
      @RequestParam UUID operationId,
      @Valid @ModelAttribute("form") ReserveReversalForm f,
      BindingResult errors,
      Model m,
      RedirectAttributes r) {
    if (!errors.hasErrors())
      try {
        service.reverse(id, movementId, f);
      } catch (BusinessException e) {
        errors.reject("business", e.getMessage());
      }
    if (errors.hasErrors()) {
      reversalModel(id, movementId, m);
      return "reserve/reversal";
    }
    r.addFlashAttribute(
        "success",
        "Alocação corrigida na data original, com histórico e justificativa preservados. O extrato"
            + " bancário permanece intacto.");
    return "redirect:/reservas/" + id;
  }
}
