package br.com.descomplicado.financas.shared;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;

@Controller
public class PageController {
  private final ModuleCatalog catalog;

  public PageController(ModuleCatalog catalog) {
    this.catalog = catalog;
  }

  @ModelAttribute
  void navigation(Model model) {
    model.addAttribute("modules", catalog.all());
  }

  @GetMapping("/")
  String home() {
    return "redirect:/dashboard";
  }

  @GetMapping("/configuracoes")
  String configuration(Model model) {
    model.addAttribute("current", catalog.find("configuracoes").orElseThrow());
    return "config/index";
  }
}
