# Arquivos da Fase 4

## Novos arquivos de implementação

- src/main/java/br/com/descomplicado/financas/creditcard/CancellationForm.java
- src/main/java/br/com/descomplicado/financas/creditcard/CardCharge.java
- src/main/java/br/com/descomplicado/financas/creditcard/CardController.java
- src/main/java/br/com/descomplicado/financas/creditcard/CardForm.java
- src/main/java/br/com/descomplicado/financas/creditcard/CardInvoice.java
- src/main/java/br/com/descomplicado/financas/creditcard/CardPurchase.java
- src/main/java/br/com/descomplicado/financas/creditcard/CardRepository.java
- src/main/java/br/com/descomplicado/financas/creditcard/CardService.java
- src/main/java/br/com/descomplicado/financas/creditcard/ChargeRepository.java
- src/main/java/br/com/descomplicado/financas/creditcard/CreditCard.java
- src/main/java/br/com/descomplicado/financas/creditcard/InvoicePaymentForm.java
- src/main/java/br/com/descomplicado/financas/creditcard/InvoiceRepository.java
- src/main/java/br/com/descomplicado/financas/creditcard/PurchaseForm.java
- src/main/java/br/com/descomplicado/financas/creditcard/PurchaseRepository.java
- src/main/java/br/com/descomplicado/financas/financing/FinancingContract.java
- src/main/java/br/com/descomplicado/financas/financing/FinancingController.java
- src/main/java/br/com/descomplicado/financas/financing/FinancingForm.java
- src/main/java/br/com/descomplicado/financas/financing/FinancingRepository.java
- src/main/java/br/com/descomplicado/financas/financing/FinancingService.java
- src/main/java/br/com/descomplicado/financas/installment/Installments.java
- src/main/resources/db/migration/V4__cartoes_financiamentos.sql
- src/main/resources/templates/creditcard/details.html
- src/main/resources/templates/creditcard/form.html
- src/main/resources/templates/creditcard/fragments.html
- src/main/resources/templates/creditcard/invoice.html
- src/main/resources/templates/creditcard/list.html
- src/main/resources/templates/creditcard/purchase.html
- src/main/resources/templates/financing/details.html
- src/main/resources/templates/financing/form.html
- src/main/resources/templates/financing/list.html

## Integrações alteradas

- account/AccountMovement.java e MovementRepository.java: quitação vinculada à fatura e estorno.
- transaction/FinancialEntry.java, EntryRepository.java, EntryView.java e EntryService.java: identidade e proteção de parcelas de financiamento; uso de categoria por compras.
- dashboard/DashboardService.java, DashboardSummary.java e templates/dashboard/index.html: consumo de cartão, categorias e caixa de faturas.
- planning/PlanningService.java e templates/planning/index.html: projeção das faturas por mês.
- templates/transaction/details.html: exclusão de previsão vinculada fica oculta e é explicada.
- shared/PageController.java: remoção dos placeholders das rotas da Fase 4.
- static/js/dashboard.js: legenda de recebido/consumo; templates/fragments/layout.html: fase atual.
- package-info.java dos módulos creditcard, financing, installment; descrições de planning e recurrence corrigidas.
- Fontes Java normalizados pelo google-java-format; alterações de formatação também podem aparecer nos demais arquivos Java.

## Testes

- Novos InstallmentsTest, CardServiceTest e FinancingServiceTest.
- DashboardServiceTest e PlanningServiceTest: integração de faturas sem duplicação.
- FoundationMvcTest e MvcFixtures: renderização, CSRF, chaves, campos inválidos e PRG.
- FoundationApplicationTest: mocks dos novos repositórios.
- FoundationPostgresIT: migrations V1–V4, concorrência de quitação, rollback, estorno, constraints e financiamento.
- EntryServiceTest: proteção de exclusão de parcela de financiamento.

## Documentação

- README.md e AGENTS.md: estado consolidado e limites.
- docs/validacao-fase-4.md e este inventário.
- docs/validacao-fase-3.md e docs/arquivos-fase-3.md: pendências documentais da fase anterior concluídas.

V1, V2 e V3 não foram modificadas. Scripts de backup/restauração, configuração de banco e volume e arquivos de credenciais foram preservados. Evidências em target/, sem dados pessoais.
