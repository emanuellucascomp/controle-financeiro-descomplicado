package br.com.descomplicado.financas.planning;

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
@RequestMapping("/planejamento")
public class PlanningController {
  private final PlanningService service;
  private final Clock clock;

  public PlanningController(PlanningService service, Clock clock) {
    this.service = service;
    this.clock = clock;
  }

  @GetMapping
  String index(
      @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month,
      Model model) {
    var selected = month == null ? YearMonth.now(clock) : month;
    var scenario = (ScenarioForm) model.getAttribute("scenario");
    boolean simulated = scenario != null && selected.equals(scenario.getMonth());
    model.addAttribute("plan", service.plan(selected, simulated ? scenario : null));
    model.addAttribute("simulated", simulated);
    if (!simulated) {
      scenario = new ScenarioForm();
      scenario.setMonth(selected);
      model.addAttribute("scenario", scenario);
    }
    return "planning/index";
  }

  @PostMapping("/simular")
  String simulate(
      @RequestParam UUID operationId,
      @Valid @ModelAttribute("scenario") ScenarioForm form,
      BindingResult errors,
      Model model,
      RedirectAttributes redirect) {
    if (!errors.hasErrors())
      try {
        service.validateScenario(form);
      } catch (BusinessException e) {
        errors.reject("business", e.getMessage());
      }
    if (errors.hasErrors()) {
      var selected = form.getMonth() == null ? YearMonth.now(clock) : form.getMonth();
      try {
        service.validateMonth(selected);
      } catch (BusinessException e) {
        selected = YearMonth.now(clock);
      }
      model.addAttribute("plan", service.plan(selected, null));
      model.addAttribute("simulated", false);
      return "planning/index";
    }
    redirect.addFlashAttribute("scenario", form);
    return "redirect:/planejamento?month=" + form.getMonth();
  }
}
