package br.com.descomplicado.financas.shared;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@ControllerAdvice
public class NavigationAdvice {
  private final ModuleCatalog modules;

  public NavigationAdvice(ModuleCatalog modules) {
    this.modules = modules;
  }

  @ModelAttribute
  public void navigation(HttpServletRequest request, Model model) {
    model.addAttribute("modules", modules.all());
    String section =
        request.getRequestURI().substring(request.getContextPath().length()).split("/", 3).length
                > 1
            ? request.getRequestURI().substring(request.getContextPath().length()).split("/", 3)[1]
            : "dashboard";
    modules.find(section).ifPresent(m -> model.addAttribute("current", m));
  }
}
