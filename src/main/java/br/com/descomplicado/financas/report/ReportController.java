package br.com.descomplicado.financas.report;

import br.com.descomplicado.financas.account.AccountService;
import br.com.descomplicado.financas.category.CategoryService;
import br.com.descomplicado.financas.shared.BusinessException;
import jakarta.validation.Valid;
import java.time.*;
import org.springframework.http.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/relatorios")
public class ReportController {
  private final ReportService service;
  private final CsvReportExporter csv;
  private final AccountService accounts;
  private final CategoryService categories;
  private final Clock clock;

  public ReportController(
      ReportService service,
      CsvReportExporter csv,
      AccountService accounts,
      CategoryService categories,
      Clock clock) {
    this.service = service;
    this.csv = csv;
    this.accounts = accounts;
    this.categories = categories;
    this.clock = clock;
  }

  @ModelAttribute("filter")
  ReportFilter filter() {
    var f = new ReportFilter();
    f.setFromMonth(YearMonth.now(clock).withMonth(1));
    f.setToMonth(YearMonth.now(clock));
    return f;
  }

  @GetMapping
  String index(@Valid @ModelAttribute("filter") ReportFilter f, BindingResult errors, Model m) {
    if (!errors.hasErrors())
      try {
        m.addAttribute("report", service.build(f));
      } catch (BusinessException e) {
        errors.reject("business", e.getMessage());
      }
    m.addAttribute("accounts", accounts.list());
    m.addAttribute("categories", categories.list());
    m.addAttribute("maxMonth", YearMonth.now(clock));
    return "report/index";
  }

  @GetMapping("/exportar/{type:competencia|caixa|mensal}")
  ResponseEntity<byte[]> export(
      @PathVariable String type,
      @Valid @ModelAttribute("filter") ReportFilter f,
      BindingResult errors) {
    if (errors.hasErrors())
      throw new BusinessException("Confira os filtros na tela de relatórios antes de exportar.");
    var report = service.build(f);
    var scope =
        (f.getCategoryId() != null && !type.equals("caixa")
                ? "-categoria-" + f.getCategoryId()
                : "")
            + (f.getAccountId() != null && !type.equals("competencia")
                ? "-conta-" + f.getAccountId()
                : "");
    var filename =
        "relatorio-" + type + "-" + f.getFromMonth() + "-" + f.getToMonth() + scope + ".csv";
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment().filename(filename).build().toString())
        .cacheControl(CacheControl.noStore())
        .body(csv.export(report, type));
  }
}
