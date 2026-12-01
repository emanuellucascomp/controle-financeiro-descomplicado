# Arquivos da Fase 6

## Novos arquivos

- src/main/java/br/com/descomplicado/financas/report/CsvReportExporter.java
- src/main/java/br/com/descomplicado/financas/report/FinancialReport.java
- src/main/java/br/com/descomplicado/financas/report/ReportController.java
- src/main/java/br/com/descomplicado/financas/report/ReportFilter.java
- src/main/java/br/com/descomplicado/financas/report/ReportService.java
- src/main/resources/templates/report/index.html
- src/main/resources/static/js/reports.js
- src/test/java/br/com/descomplicado/financas/report/ReportServiceTest.java
- src/test/java/br/com/descomplicado/financas/report/CsvReportExporterTest.java

## Integrações alteradas

- transaction/EntryService.java: consulta por intervalo de competência/categoria, preservando os fluxos de gravação.
- creditcard/ChargeRepository.java: parcelas por intervalo de competência/categoria, sem misturar quitação com consumo.
- account/MovementRepository.java: movimentos por intervalo financeiro/conta, incluindo estornos.
- shared/PageController.java: rota de Relatórios entregue ao controller funcional; Configurações continua funcional sem fallback de placeholder.
- report/package-info.java: módulo implementado; backup/package-info.java: documentação corrigida para os scripts existentes.
- templates/config/index.html e fragments/layout.html: etapa atual Fase 6.

## Testes alterados

- shared/FoundationMvcTest.java e MvcFixtures.java: relatório real sobre fontes mockadas sintéticas, filtros, escape, download/headers, BOM e arquivos de evidência.
- FoundationPostgresIT.java: relatório integrado a receitas, despesas, cartão, transferência e reserva; verificação de ausência de escritas. Execução PostgreSQL pendente.

## Documentação

- README.md e AGENTS.md: roteiro funcional concluído no código, uso, limites e validações ainda pendentes.
- docs/validacao-fase-6.md e este inventário.

Nenhuma migration V6: relatórios são somente leitura. V1–V5 preservadas por hash. Banco/Compose/volume, credenciais, scripts de backup/restauração e bibliotecas locais não foram modificados. Somente fontes Java pertinentes à fase foram formatados. Evidências em target/, sem dados pessoais.
