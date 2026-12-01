package br.com.descomplicado.financas.dashboard;

import java.time.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
public class DashboardController {
  private final DashboardService service;
  private final Clock clock;

  public DashboardController(DashboardService service, Clock clock) {
    this.service = service;
    this.clock = clock;
  }

  @GetMapping("/dashboard")
  String dashboard(
      @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month,
      Model model) {
    var selected = month == null ? YearMonth.now(clock) : month;
    model.addAttribute("summary", service.summary(selected));
    return "dashboard/index";
  }
}
