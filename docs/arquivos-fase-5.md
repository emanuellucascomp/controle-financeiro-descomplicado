# Arquivos da Fase 5

## Novos arquivos

- src/main/java/br/com/descomplicado/financas/reserve/AllocationForm.java
- src/main/java/br/com/descomplicado/financas/reserve/ReserveController.java
- src/main/java/br/com/descomplicado/financas/reserve/ReserveForm.java
- src/main/java/br/com/descomplicado/financas/reserve/ReserveGoal.java
- src/main/java/br/com/descomplicado/financas/reserve/ReserveMovement.java
- src/main/java/br/com/descomplicado/financas/reserve/ReserveMovementRepository.java
- src/main/java/br/com/descomplicado/financas/reserve/ReservePosition.java
- src/main/java/br/com/descomplicado/financas/reserve/ReserveRepository.java
- src/main/java/br/com/descomplicado/financas/reserve/ReserveReversalForm.java
- src/main/java/br/com/descomplicado/financas/reserve/ReserveService.java
- src/main/java/br/com/descomplicado/financas/reserve/YieldForm.java
- src/main/resources/db/migration/V5__reservas_financeiras.sql
- src/main/resources/templates/reserve/allocation.html
- src/main/resources/templates/reserve/details.html
- src/main/resources/templates/reserve/form.html
- src/main/resources/templates/reserve/fragments.html
- src/main/resources/templates/reserve/list.html
- src/main/resources/templates/reserve/reversal.html
- src/main/resources/templates/reserve/yield.html
- src/test/java/br/com/descomplicado/financas/reserve/ReserveServiceTest.java

## Integrações alteradas

- account/AccountService.java e AccountView.java: reservado/livre por conta e proteção da abertura após histórico de alocação.
- account/AccountController.java, templates/account/list.html e statement.html: indicadores atuais, sem mudar extrato de caixa.
- account/MovementRepository.java: consulta de recebimentos elegíveis e vínculo de rendimento ativo.
- transaction/EntryService.java: bloqueio do estorno de recebimento ainda vinculado a reserva.
- dashboard/DashboardService.java, DashboardSummary.java e templates/dashboard/index.html: posição patrimonial por data, sem duplicação.
- planning/PlanningService.java e templates/planning/index.html: livre projetado e com cenário, descontando alocação atual constante.
- shared/PageController.java: reserva sai do placeholder; apenas relatórios continuam reservados entre os módulos futuros.
- reserve/package-info.java: módulo implementado na Fase 5.
- static/css/app.css: progress nativo com estilo local; templates/fragments/layout.html: fase atual.

## Testes alterados

- AccountServiceTest: abertura protegida e saldo livre negativo/positivo.
- EntryServiceTest: estorno de receita condicionado à correção do vínculo.
- DashboardServiceTest e PlanningServiceTest: reserva já dentro do patrimônio, datas históricas e horizonte sem duplicação.
- FoundationMvcTest e MvcFixtures: telas, CSRF, chave explícita, PRG, preservação de campos e escape.
- FoundationApplicationTest: mocks dos novos repositórios, sem banco pessoal.
- FoundationPostgresIT: migrations V1–V5, concorrência por saldo/recebimento, rollback, correção e constraints; execução pendente.

## Documentação

- README.md e AGENTS.md: uso, invariantes, limitações e estado atual.
- docs/validacao-fase-5.md e este inventário.

V1–V4 preservadas, com hashes conferidos antes/depois. Banco/Compose/volume, credenciais, scripts de backup/restauração e bibliotecas locais não foram modificados. Fontes Java alterados foram formatados com google-java-format; demais fontes não foram reformados nesta fase. Evidências em target/, sem dados pessoais.
