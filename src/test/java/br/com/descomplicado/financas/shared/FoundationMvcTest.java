package br.com.descomplicado.financas.shared;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import br.com.descomplicado.financas.account.AccountController;
import br.com.descomplicado.financas.category.CategoryController;
import br.com.descomplicado.financas.config.SecurityConfig;
import br.com.descomplicado.financas.dashboard.DashboardController;
import br.com.descomplicado.financas.dashboard.DashboardService;
import br.com.descomplicado.financas.transaction.EntryController;
import java.time.Clock;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.stereotype.Controller;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.spring6.templateresolver.SpringResourceTemplateResolver;
import org.thymeleaf.spring6.view.ThymeleafViewResolver;

@SpringJUnitConfig(FoundationMvcTest.TestConfig.class)
@WebAppConfiguration
class FoundationMvcTest {
  @Autowired WebApplicationContext context;
  @Autowired Clock clock;
  MockMvc mvc;

  @BeforeEach
  void setUp() {
    mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
  }

  @Test
  void rootUsesRedirect() throws Exception {
    mvc.perform(get("/"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/dashboard"));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "dashboard",
        "planejamento",
        "receitas",
        "despesas",
        "contas",
        "cartoes",
        "financiamentos",
        "recorrencias",
        "reservas",
        "categorias",
        "relatorios",
        "configuracoes"
      })
  void pagesRenderWithoutAuthenticationAndWithLocalResources(String path) throws Exception {
    var result =
        mvc.perform(get("/" + path))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("pt-BR")))
            .andExpect(content().string(containsString("/vendor/bootstrap/bootstrap.min.css")))
            .andExpect(content().string(not(containsString("https://cdn"))))
            .andExpect(
                header().string("Content-Security-Policy", containsString("form-action 'self'")))
            .andReturn();
    String previewDirectory = System.getProperty("preview.output");
    if (previewDirectory != null) {
      var directory = java.nio.file.Path.of(previewDirectory);
      java.nio.file.Files.createDirectories(directory);
      java.nio.file.Files.writeString(
          directory.resolve(path + ".html"), result.getResponse().getContentAsString());
    }
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "/categorias/nova",
        "/categorias/2/editar",
        "/contas/nova",
        "/contas/10/editar",
        "/contas/10/extrato",
        "/contas/10/ajuste",
        "/contas/transferencias",
        "/receitas/novo",
        "/despesas/novo",
        "/despesas/1/editar",
        "/receitas/1/realizar",
        "/despesas/1/realizar",
        "/despesas/1",
        "/despesas/2",
        "/recorrencias/nova",
        "/recorrencias/1/editar",
        "/cartoes/novo",
        "/cartoes/1/editar",
        "/cartoes/1",
        "/cartoes/1/compras/nova",
        "/cartoes/faturas/1",
        "/cartoes/faturas/2",
        "/financiamentos/novo",
        "/financiamentos/1",
        "/reservas/nova",
        "/reservas/1",
        "/reservas/1/editar",
        "/reservas/1/alocar",
        "/reservas/1/liberar",
        "/reservas/1/rendimentos",
        "/reservas/1/movimentos/1/estornar"
      })
  void financialFormsAndDetailsRenderWithCsrf(String path) throws Exception {
    var result = mvc.perform(get(path)).andExpect(status().isOk()).andReturn();
    if (result.getResponse().getContentAsString().contains("<form")) {
      org.junit.jupiter.api.Assertions.assertTrue(
          result.getResponse().getContentAsString().contains("_csrf"));
    }
    String output = System.getProperty("preview.output");
    if (output != null) {
      var directory = java.nio.file.Path.of(output);
      java.nio.file.Files.createDirectories(directory);
      java.nio.file.Files.writeString(
          directory.resolve(path.substring(1).replace('/', '-') + ".html"),
          result.getResponse().getContentAsString());
    }
  }

  @Test
  void formsRejectInvalidValuesAndRetainUserInput() throws Exception {
    mvc.perform(
            post("/despesas")
                .with(csrf())
                .param("description", "Texto preservado")
                .param("expectedAmount", "-1")
                .param("operationId", java.util.UUID.randomUUID().toString()))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("Texto preservado")))
        .andExpect(content().string(containsString("Confira os dados")));
    mvc.perform(post("/contas").param("name", "Conta")).andExpect(status().isForbidden());
    mvc.perform(
            post("/contas/transferencias")
                .with(csrf())
                .param("amount", "0")
                .param("operationId", java.util.UUID.randomUUID().toString()))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("Confira os dados")));
    mvc.perform(post("/receitas").with(csrf())).andExpect(status().isBadRequest());
    mvc.perform(get("/dashboard").param("month", "invalido")).andExpect(status().isBadRequest());
    mvc.perform(get("/despesas/1"))
        .andExpect(content().string(not(containsString("<script>alert(1)</script>"))));
  }

  @Test
  void validFinancialPostsUsePrgAndForwardTheOperationKey() throws Exception {
    var token = java.util.UUID.randomUUID();
    mvc.perform(
            post("/despesas/1/realizar")
                .with(csrf())
                .param("amount", "123.45")
                .param("date", "2026-12-15")
                .param("operationId", token.toString()))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/despesas/1"));
    var service = context.getBean(br.com.descomplicado.financas.transaction.EntryService.class);
    var form =
        org.mockito.ArgumentCaptor.forClass(
            br.com.descomplicado.financas.transaction.SettlementForm.class);
    org.mockito.Mockito.verify(service)
        .settle(
            org.mockito.ArgumentMatchers.eq(1L),
            org.mockito.ArgumentMatchers.eq(
                br.com.descomplicado.financas.transaction.EntryKind.EXPENSE),
            form.capture());
    assertEquals(token, form.getValue().getOperationId());
    assertEquals(new java.math.BigDecimal("123.45"), form.getValue().getAmount());
  }

  @Test
  void recurrenceAndSimulationFormsValidateCsrfKeysAndPrg() throws Exception {
    mvc.perform(post("/recorrencias")).andExpect(status().isForbidden());
    mvc.perform(post("/recorrencias").with(csrf())).andExpect(status().isBadRequest());
    mvc.perform(
            post("/recorrencias")
                .with(csrf())
                .param("operationId", java.util.UUID.randomUUID().toString())
                .param("description", "Texto preservado da regra")
                .param("amount", "-1"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("Texto preservado da regra")))
        .andExpect(content().string(containsString("Confira os dados")));
    mvc.perform(
            post("/recorrencias")
                .with(csrf())
                .param("operationId", java.util.UUID.randomUUID().toString())
                .param("description", "Aluguel")
                .param("amount", "100.00")
                .param("kind", "EXPENSE")
                .param("categoryId", "2")
                .param("accountId", "10")
                .param("startMonth", "2026-12")
                .param("dueDay", "31")
                .param("intervalMonths", "1"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/recorrencias"));
    mvc.perform(post("/planejamento/simular")).andExpect(status().isForbidden());
    mvc.perform(post("/planejamento/simular").with(csrf())).andExpect(status().isBadRequest());
    mvc.perform(
            post("/planejamento/simular")
                .with(csrf())
                .param("operationId", java.util.UUID.randomUUID().toString())
                .param("month", "2027-01")
                .param("extraIncome", "55.55")
                .param("extraExpense", "-1"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("55.55")))
        .andExpect(content().string(containsString("Confira os dados")));
    var result =
        mvc.perform(
                post("/planejamento/simular")
                    .with(csrf())
                    .param("operationId", java.util.UUID.randomUUID().toString())
                    .param("month", "2027-01")
                    .param("extraIncome", "55.55")
                    .param("extraExpense", "10.25"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/planejamento?month=2027-01"))
            .andReturn();
    mvc.perform(get("/planejamento").param("month", "2027-01").flashAttrs(result.getFlashMap()))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("Saldo final com cenário")))
        .andExpect(
            content().string(containsString("Nenhuma previsão ou movimentação foi gravada")));
    mvc.perform(
            post("/planejamento/simular")
                .with(csrf())
                .param("operationId", java.util.UUID.randomUUID().toString())
                .param("month", "2026-11")
                .param("extraIncome", "0")
                .param("extraExpense", "0"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("próximos 11 meses.")));
    mvc.perform(get("/recorrencias/1/encerrar")).andExpect(status().is4xxClientError());
    mvc.perform(
            post("/recorrencias/1/encerrar")
                .with(csrf())
                .param("operationId", java.util.UUID.randomUUID().toString()))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/recorrencias"));
  }

  @Test
  void phase4FormsRequireCsrfAndOperationKeysAndRetainInvalidValues() throws Exception {
    for (var path :
        java.util.List.of(
            "/cartoes", "/cartoes/1/compras", "/cartoes/faturas/1/quitar", "/financiamentos")) {
      mvc.perform(post(path)).andExpect(status().isForbidden());
      mvc.perform(post(path).with(csrf())).andExpect(status().isBadRequest());
    }
    mvc.perform(
            post("/cartoes/1/compras")
                .with(csrf())
                .param("operationId", java.util.UUID.randomUUID().toString())
                .param("description", "Compra preservada")
                .param("total", "-1"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("Compra preservada")))
        .andExpect(content().string(containsString("Confira os dados")));
    mvc.perform(
            post("/cartoes/faturas/1/quitar")
                .with(csrf())
                .param("operationId", java.util.UUID.randomUUID().toString())
                .param("accountId", "10")
                .param("date", "invalida"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("invalida")));
    mvc.perform(
            post("/financiamentos")
                .with(csrf())
                .param("operationId", java.util.UUID.randomUUID().toString())
                .param("description", "Contrato preservado")
                .param("totalNominal", "0"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("Contrato preservado")));
    mvc.perform(
            post("/cartoes/1/compras/1/cancelar")
                .with(csrf())
                .param("operationId", java.util.UUID.randomUUID().toString())
                .param("reason", ""))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("Confira os dados")));
  }

  @Test
  void phase4ValidPostsUsePrgAndForwardTheKey() throws Exception {
    var token = java.util.UUID.randomUUID();
    mvc.perform(
            post("/cartoes/faturas/1/quitar")
                .with(csrf())
                .param("operationId", token.toString())
                .param("accountId", "10")
                .param("date", "2026-12-15"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/cartoes/faturas/1"));
    var capture =
        org.mockito.ArgumentCaptor.forClass(
            br.com.descomplicado.financas.creditcard.InvoicePaymentForm.class);
    org.mockito.Mockito.verify(
            context.getBean(br.com.descomplicado.financas.creditcard.CardService.class))
        .pay(org.mockito.ArgumentMatchers.eq(1L), capture.capture());
    assertEquals(token, capture.getValue().getOperationId());
    assertEquals(10L, capture.getValue().getAccountId());
    mvc.perform(
            post("/cartoes/1/compras")
                .with(csrf())
                .param("operationId", java.util.UUID.randomUUID().toString())
                .param("description", "Compra")
                .param("total", "100.00")
                .param("purchaseDate", "2026-12-15")
                .param("categoryId", "2")
                .param("installments", "3"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/cartoes/1"));
    mvc.perform(
            post("/financiamentos")
                .with(csrf())
                .param("operationId", java.util.UUID.randomUUID().toString())
                .param("description", "Contrato")
                .param("totalNominal", "100.00")
                .param("installments", "3")
                .param("firstDueDate", "2026-12-31")
                .param("categoryId", "2")
                .param("accountId", "10"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/financiamentos"));
    mvc.perform(get("/cartoes/faturas/1/quitar")).andExpect(status().isMethodNotAllowed());
  }

  @Test
  void reserveFormsRequireCsrfAndExplicitKeysAndPreserveInvalidFields() throws Exception {
    for (var path :
        java.util.List.of(
            "/reservas",
            "/reservas/1/alocar",
            "/reservas/1/liberar",
            "/reservas/1/rendimentos",
            "/reservas/1/movimentos/1/estornar")) {
      mvc.perform(post(path)).andExpect(status().isForbidden());
      mvc.perform(post(path).with(csrf())).andExpect(status().isBadRequest());
    }
    mvc.perform(
            post("/reservas")
                .with(csrf())
                .param("operationId", java.util.UUID.randomUUID().toString())
                .param("name", "Meta preservada")
                .param("targetAmount", "-1"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("Meta preservada")))
        .andExpect(content().string(containsString("Confira os dados")));
    mvc.perform(
            post("/reservas/1/alocar")
                .with(csrf())
                .param("operationId", java.util.UUID.randomUUID().toString())
                .param("amount", "0")
                .param("description", "Motivo preservado"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("Motivo preservado")))
        .andExpect(content().string(containsString("Confira os dados")));
    mvc.perform(
            post("/reservas/1/rendimentos")
                .with(csrf())
                .param("operationId", java.util.UUID.randomUUID().toString())
                .param("description", "Rendimento preservado"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("Rendimento preservado")));
    mvc.perform(
            post("/reservas/1/movimentos/1/estornar")
                .with(csrf())
                .param("operationId", java.util.UUID.randomUUID().toString()))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("Confira os dados")));
    mvc.perform(get("/reservas/1"))
        .andExpect(content().string(not(containsString("<script>alert(1)</script>"))));
  }

  @Test
  void reserveBusinessErrorsRetainTheAmountAndReason() throws Exception {
    var service = context.getBean(br.com.descomplicado.financas.reserve.ReserveService.class);
    org.mockito.Mockito.doThrow(
            new BusinessException("Saldo livre insuficiente na conta de teste."))
        .doNothing()
        .when(service)
        .allocate(org.mockito.ArgumentMatchers.eq(1L), org.mockito.ArgumentMatchers.any());
    mvc.perform(
            post("/reservas/1/alocar")
                .with(csrf())
                .param("operationId", java.util.UUID.randomUUID().toString())
                .param("amount", "900.25")
                .param("description", "Valor preservado"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("900.25")))
        .andExpect(content().string(containsString("Valor preservado")))
        .andExpect(content().string(containsString("Saldo livre insuficiente")));
  }

  @Test
  void reserveSuccessfulPostsUsePrgAndForwardTheOperationKey() throws Exception {
    var service = context.getBean(br.com.descomplicado.financas.reserve.ReserveService.class);
    org.mockito.Mockito.clearInvocations(service);
    var token = java.util.UUID.randomUUID();
    mvc.perform(get("/reservas/1/alocar")).andExpect(status().isOk());
    org.mockito.Mockito.verify(service, org.mockito.Mockito.never())
        .allocate(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    mvc.perform(
            post("/reservas/1/alocar")
                .with(csrf())
                .param("operationId", token.toString())
                .param("amount", "50.25")
                .param("description", "Aporte sintético"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/reservas/1"));
    var capture =
        org.mockito.ArgumentCaptor.forClass(
            br.com.descomplicado.financas.reserve.AllocationForm.class);
    org.mockito.Mockito.verify(service)
        .allocate(org.mockito.ArgumentMatchers.eq(1L), capture.capture());
    assertEquals(token, capture.getValue().getOperationId());
    assertEquals(new java.math.BigDecimal("50.25"), capture.getValue().getAmount());
    mvc.perform(
            post("/reservas/1/liberar")
                .with(csrf())
                .param("operationId", java.util.UUID.randomUUID().toString())
                .param("amount", "10.00")
                .param("description", "Liberar saldo"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/reservas/1"));
    mvc.perform(
            post("/reservas/1/rendimentos")
                .with(csrf())
                .param("operationId", java.util.UUID.randomUUID().toString())
                .param("sourceMovementId", "30")
                .param("description", "Rendimento"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/reservas/1"));
    mvc.perform(
            post("/reservas/1/movimentos/1/estornar")
                .with(csrf())
                .param("operationId", java.util.UUID.randomUUID().toString())
                .param("description", "Corrigir aporte"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/reservas/1"));
    mvc.perform(
            post("/reservas")
                .with(csrf())
                .param("operationId", java.util.UUID.randomUUID().toString())
                .param("name", "Nova meta")
                .param("accountId", "10")
                .param("targetAmount", "1000.00"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/reservas"));
  }

  @Test
  void reportsRenderComparisonsAndPreserveInvalidFiltersWithoutExposingRawHtml() throws Exception {
    mvc.perform(get("/relatorios").param("fromMonth", "2026-10").param("toMonth", "2026-12"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("Comparação por competência")))
        .andExpect(content().string(containsString("2026-07")))
        .andExpect(content().string(containsString("report-consumption-chart")))
        .andExpect(content().string(not(containsString("<script>alert(1)</script>"))));
    mvc.perform(get("/relatorios").param("fromMonth", "2026-12").param("toMonth", "2026-11"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("Confira os dados")))
        .andExpect(content().string(containsString("value=\"2026-12\"")))
        .andExpect(content().string(not(containsString("id=\"report-consumption-chart\""))));
    mvc.perform(get("/relatorios").param("fromMonth", "invalido"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("invalido")))
        .andExpect(content().string(containsString("Confira os dados")));
    mvc.perform(get("/relatorios").param("fromMonth", "2026-12").param("toMonth", "2027-01"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("Confira os dados")));
    mvc.perform(get("/relatorios").param("categoryId", "99"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("Confira os dados")));
    mvc.perform(get("/relatorios").param("accountId", "99"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("Confira os dados")));
  }

  @org.junit.jupiter.params.ParameterizedTest
  @org.junit.jupiter.params.provider.ValueSource(strings = {"competencia", "caixa", "mensal"})
  void reportExportsUseSafeDownloadHeadersAndMatchTheSelectedFilters(String type) throws Exception {
    var result =
        mvc.perform(
                get("/relatorios/exportar/" + type)
                    .param("fromMonth", "2026-12")
                    .param("toMonth", "2026-12")
                    .param("categoryId", "2")
                    .param("accountId", "20"))
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith("text/csv"))
            .andExpect(
                header()
                    .string(
                        "Content-Disposition",
                        containsString(
                            "attachment; filename=\"relatorio-"
                                + type
                                + "-2026-12-2026-12"
                                + (!type.equals("caixa") ? "-categoria-2" : "")
                                + (!type.equals("competencia") ? "-conta-20" : "")
                                + ".csv\"")))
            .andExpect(header().string("Cache-Control", containsString("no-store")))
            .andExpect(header().string("X-Content-Type-Options", "nosniff"))
            .andReturn();
    var bytes = result.getResponse().getContentAsByteArray();
    assertEquals(0xEF, bytes[0] & 0xFF);
    assertEquals(0xBB, bytes[1] & 0xFF);
    assertEquals(0xBF, bytes[2] & 0xFF);
    var text = new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
    if (type.equals("competencia")) {
      org.junit.jupiter.api.Assertions.assertTrue(text.contains("Parcela de cartão"));
      org.junit.jupiter.api.Assertions.assertFalse(text.contains("Lançamento de teste 1"));
    }
    String output = System.getProperty("preview.output");
    if (output != null)
      java.nio.file.Files.write(java.nio.file.Path.of(output, "relatorio-" + type + ".csv"), bytes);
  }

  @Test
  void invalidReportExportsNeverBecomeDownloadsAndPostDoesNotGenerateReports() throws Exception {
    mvc.perform(
            get("/relatorios/exportar/caixa")
                .param("fromMonth", "2026-12")
                .param("toMonth", "2026-11"))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(header().doesNotExist("Content-Disposition"));
    mvc.perform(get("/relatorios/exportar/mensal").param("fromMonth", "invalido"))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(header().doesNotExist("Content-Disposition"));
    mvc.perform(get("/relatorios/exportar/invalido")).andExpect(status().isNotFound());
    mvc.perform(post("/relatorios").with(csrf())).andExpect(status().isMethodNotAllowed());
  }

  @Test
  void financialClockUsesFortaleza() {
    assertEquals(ZoneId.of("America/Fortaleza"), clock.getZone());
  }

  @Test
  void postRequiresCsrfAndRedirectsAfterSuccess() throws Exception {
    mvc.perform(post("/test/form")).andExpect(status().isForbidden());
    mvc.perform(post("/test/form").with(csrf()))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/dashboard"));
  }

  @Test
  void errorsDoNotExposeSensitiveExceptionMessages() throws Exception {
    mvc.perform(get("/test/failure"))
        .andExpect(status().isInternalServerError())
        .andExpect(content().string(not(containsString("dado-sigiloso"))));
    mvc.perform(get("/test/invalid")).andExpect(status().isBadRequest());
    mvc.perform(get("/inexistente")).andExpect(status().isNotFound());
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "/css/app.css",
        "/js/app.js",
        "/js/reports.js",
        "/vendor/bootstrap/bootstrap.min.css",
        "/vendor/bootstrap/bootstrap.bundle.min.js",
        "/vendor/bootstrap-icons/bootstrap-icons.min.css",
        "/vendor/bootstrap-icons/fonts/bootstrap-icons.woff2",
        "/vendor/chartjs/chart.umd.min.js"
      })
  void localAssetsAreAvailable(String path) throws Exception {
    mvc.perform(get(path)).andExpect(status().isOk());
  }

  @Configuration
  @EnableWebMvc
  @EnableWebSecurity
  @Import({
    SecurityConfig.class,
    PageController.class,
    ModuleCatalog.class,
    NavigationAdvice.class,
    GlobalExceptionHandler.class,
    TestEndpoints.class,
    MvcFixtures.class,
    AccountController.class,
    CategoryController.class,
    EntryController.class,
    DashboardController.class,
    DashboardService.class,
    br.com.descomplicado.financas.planning.PlanningController.class,
    br.com.descomplicado.financas.planning.PlanningService.class,
    br.com.descomplicado.financas.recurrence.RecurrenceController.class,
    br.com.descomplicado.financas.creditcard.CardController.class,
    br.com.descomplicado.financas.financing.FinancingController.class,
    br.com.descomplicado.financas.reserve.ReserveController.class,
    br.com.descomplicado.financas.report.ReportController.class,
    br.com.descomplicado.financas.report.CsvReportExporter.class
  })
  static class TestConfig implements WebMvcConfigurer {
    @Bean
    SpringResourceTemplateResolver templateResolver() {
      var resolver = new SpringResourceTemplateResolver();
      resolver.setPrefix("classpath:/templates/");
      resolver.setSuffix(".html");
      resolver.setCharacterEncoding("UTF-8");
      return resolver;
    }

    @Bean
    SpringTemplateEngine templateEngine() {
      var engine = new SpringTemplateEngine();
      engine.setTemplateResolver(templateResolver());
      return engine;
    }

    @Bean
    ThymeleafViewResolver viewResolver() {
      var resolver = new ThymeleafViewResolver();
      resolver.setTemplateEngine(templateEngine());
      resolver.setCharacterEncoding("UTF-8");
      return resolver;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
      registry.addResourceHandler("/css/**").addResourceLocations("classpath:/static/css/");
      registry.addResourceHandler("/js/**").addResourceLocations("classpath:/static/js/");
      registry.addResourceHandler("/vendor/**").addResourceLocations("classpath:/static/vendor/");
    }
  }

  @Controller
  static class TestEndpoints {
    @PostMapping("/test/form")
    String submit() {
      return "redirect:/dashboard";
    }

    @GetMapping("/test/failure")
    String fail() {
      throw new IllegalStateException("dado-sigiloso");
    }

    @GetMapping("/test/invalid")
    String invalid() {
      throw new IllegalArgumentException("dado-sigiloso");
    }
  }
}
