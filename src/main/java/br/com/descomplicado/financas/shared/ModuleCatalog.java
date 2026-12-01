package br.com.descomplicado.financas.shared;

import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class ModuleCatalog {
  public record Module(String path, String title, String icon, int phase, String description) {}

  private final List<Module> modules =
      List.of(
          new Module(
              "dashboard",
              "Dashboard",
              "grid-1x2",
              2,
              "Uma visão clara das receitas, despesas e próximos vencimentos."),
          new Module(
              "planejamento",
              "Planejamento mensal",
              "calendar3",
              3,
              "Antecipe o saldo do mês e explore cenários financeiros."),
          new Module(
              "receitas",
              "Receitas",
              "arrow-down-left",
              2,
              "Acompanhe valores previstos e recebidos."),
          new Module(
              "despesas",
              "Despesas",
              "arrow-up-right",
              2,
              "Organize pagamentos e acompanhe os vencimentos."),
          new Module(
              "contas",
              "Contas bancárias",
              "bank",
              2,
              "Consulte saldos e movimentações das suas contas."),
          new Module(
              "cartoes",
              "Cartões de crédito",
              "credit-card",
              4,
              "Organize compras, parcelas e faturas."),
          new Module(
              "financiamentos",
              "Financiamentos",
              "house",
              4,
              "Acompanhe parcelas e compromissos de longo prazo."),
          new Module(
              "recorrencias",
              "Recorrências",
              "arrow-repeat",
              3,
              "Organize receitas e despesas que se repetem."),
          new Module(
              "reservas",
              "Reservas financeiras",
              "piggy-bank",
              5,
              "Acompanhe seus objetivos e valores reservados."),
          new Module(
              "categorias",
              "Categorias",
              "tags",
              2,
              "Classifique receitas e despesas de forma simples."),
          new Module(
              "relatorios",
              "Relatórios",
              "bar-chart",
              6,
              "Compare períodos e acompanhe sua evolução financeira."),
          new Module(
              "configuracoes",
              "Configurações",
              "gear",
              1,
              "Informações sobre a instalação e proteção dos dados."));

  public List<Module> all() {
    return modules;
  }

  public Optional<Module> find(String path) {
    return modules.stream().filter(module -> module.path().equals(path)).findFirst();
  }
}
