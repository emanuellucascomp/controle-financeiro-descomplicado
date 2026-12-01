# Validação da Fase 4

Data: 1º de dezembro de 2026. Escopo autorizado: cartões de crédito e financiamentos, conforme ModuleCatalog e as regras financeiras de AGENTS.md. Reservas e relatórios permanecem para Fases 5/6. Nenhum banco, volume ou backup pessoal foi alterado.

## Entregas

- Cartões com apelido, limite, fechamento, vencimento, versão e situação. Limite disponível estimado desconta todas as parcelas em faturas não quitadas; novas compras acima do disponível são recusadas.
- Compra com categoria de despesa, total, data, até 120 parcelas e primeira fatura calculada. Compras no fechamento vão para a próxima fatura. Ajuste limitado a um mês para trás/frente, sem fechar antes da compra, com justificativa e preservação do mês padrão.
- Parcelas de compra distribuídas exatamente pelo total. Resíduos de centavos nas primeiras parcelas; calendário ajustado ao último dia do mês.
- Faturas por cartão/mês com datas congeladas e quitação integral pela conta e data efetivas. Movimentação INVOICE vinculada à fatura, sem financial_entry de despesa adicional.
- Estorno de quitação na data original, apontando ao movimento original. Permite conta/cartão inativo para corrigir histórico. Compra nova exige cartão ativo; quitação continua possível em cartão inativo.
- Correção de compra por cancelamento justificado, sem apagar registros. Exige todas as faturas vinculadas em aberto; quitações devem ser estornadas antes. Não representa devolução efetiva posterior.
- Contrato de financiamento com total nominal, até 600 parcelas mensais, vencimento inicial, categoria e conta. Gera apenas previsões de despesas; usa confirmação integral, edição de pendente, cancelamento e estorno existentes.
- Contrato original preservado; resumo mostra total nominal das previsões restantes, pagamentos efetivos e quantidades. Não chama essa soma de saldo devedor oficial.
- Dashboard e planejamento integram consumo de cartão por competência/categoria e faturas no caixa por vencimento. Financiamentos entram pelas despesas já geradas.
- Nova migration V4. V1/V2/V3 preservadas. Mantidos CSRF, CSP, recursos locais, PRG e Hibernate validate.

## Resultados reais

| Verificação | Resultado |
| --- | --- |
| Compilação / testes locais Java 21 | 121 aprovados, zero falhas, erros ou ignorados |
| `mvnw.cmd package` | Sucesso; 121 testes aprovados e JAR executável gerado |
| MVC / templates | Novas páginas, formulários e faturas abertas/quitadas renderizados com fixtures sintéticas |
| Formulários | CSRF, chave de operação obrigatória, preservação de campos inválidos e PRG aprovados |
| Regras financeiras | Centavos, calendário, fechamento, limite, pagamento, estorno, cancelamento e projeção sem duplicação aprovados com mocks |
| verify / Testcontainers | Falhou antes de iniciar PostgreSQL: ambiente Docker inválido/inacessível |
| docker info | Acesso negado ao pipe dockerDesktopLinuxEngine |
| PostgreSQL / migrations / JPA / concorrência | Não executados; pendentes |
| Inspeção visual desktop/móvel | Pendente; renderização MVC não equivale a inspeção visual |
| Backup / restauração | Não executados; scripts preservados |

O teste HTTP real usa repositórios mockados; não valida o banco. A falha de integração não é ignorada nem contada como aprovação.

## Concorrência e integridade

- Formulários mutáveis passam OperationGuard antes dos efeitos, dentro da mesma transação.
- Operações do cartão bloqueiam primeiro o cartão. Quitação/estorno bloqueiam depois a fatura e a conta. O identificador do cartão é consultado como escalar antes dos locks para evitar carregar uma fatura com estado antigo antes de esperar pelo bloqueio.
- Criação de compras e cancelamentos também são serializados pelo cartão. Composição de fatura quitada não é modificada.
- Conta é bloqueada antes de gravar qualquer movimento. A abertura continua protegida após o primeiro histórico, inclusive quitação estornada.
- Constraints: fatura única por cartão/mês, parcela única por compra/posição e compra/fatura, FK composta para impedir parcela em cartão diferente, categoria obrigatoriamente de despesa, vínculo de parcela de financiamento único, vínculo exclusivo do movimento e pagamento com valor/data completos.
- Total pago integralmente é calculado no servidor; o formulário não escolhe um valor parcial. Estorno gera registro oposto com a mesma data e vínculo à fatura.

Os testes PostgreSQL preparados cobrem pagamentos concorrentes com chaves diferentes (um único débito), repetição da mesma chave, rollback e reutilização da chave após data inválida, estorno/requitação, consumo e projeção antes/depois da quitação, cancelamento e preservação de parcelas, constraints, e liquidação/estorno de financiamento. Esses cenários não chegaram a executar neste ambiente.

## Critérios financeiros e limitações

A parcela da compra pertence à competência da fatura. É consumo contratado, mesmo sem quitação. O pagamento da fatura é caixa e nunca novo consumo. No dashboard, despesas previstas incluem compras; despesas pagas diretamente e resultado dos lançamentos continuam referentes às receitas/despesas diretas. Consumo total = despesas diretas realizadas + parcelas ativas de cartão da competência. Resultado com consumo contratado = receitas recebidas − consumo total.

Projeção = saldo realizado atual + receitas pendentes − despesas diretas pendentes − faturas pendentes até o horizonte, inclusive atrasadas. O fluxo transporta os saldos entre os meses intermediários. Após quitar, o saldo realizado diminui e a fatura sai das pendências; a projeção não muda por dupla contagem. Meses passados usam o saldo histórico.

- Cartões: sem pagamento parcial, juros/rotativo, parcelamento de fatura, anuidade automática, créditos de lojista, importação ou devoluções em outra data. O limite disponível é local e estimado. Ciclo protegido após a primeira fatura.
- Financiamentos: divisão nominal mensal, sem SAC/Price, taxas, indexadores, seguros, amortização ou antecipação. O usuário informa o total nominal das parcelas que deseja acompanhar. Não é simulação oficial de crédito. Correções são individuais nas previsões; não há renegociação em lote.
- Nenhuma reserva, relatório/exportação ou autenticação foi antecipada. A execução continua local.

## Evidências

Arquivos ignorados em target/: phase4-test.log, phase4-package.log, phase4-verify.log, phase4-preview/, surefire-reports/, failsafe-reports/ e controle-financeiro-0.1.0-SNAPSHOT.jar. Pré-visualizações contêm somente dados sintéticos. O inventário está em arquivos-fase-4.md.

## Validação manual

Execute somente em instalação de teste, com dados fictícios. Antes de atualizar instalação com dados, faça backup e preserve .env/volume. Não remova volumes.

1. Restabeleça o Docker Engine e execute `.\mvnw.cmd verify` com JDK 21. Confirme V1–V4 e Hibernate validate no PostgreSQL descartável antes de considerar persistência validada.
2. Crie conta de teste com R$ 1.000,00 na abertura e cartão com limite R$ 5.000,00, fechamento 20 e vencimento 28.
3. Registre compra de R$ 100,00 em três parcelas, antes do fechamento: R$ 33,34, R$ 33,33 e R$ 33,33 em faturas consecutivas. Saldo bancário deve permanecer R$ 1.000,00; disponível estimado, R$ 4.900,00.
4. Compare compra no dia 19 e no dia 20: no fechamento, a primeira fatura vai ao mês seguinte. Ajuste-a com justificativa e confira o padrão e o ajuste no histórico.
5. Selecione um mês curto e verifique fechamento/vencimento ajustados e retorno ao dia original no mês seguinte.
6. Consulte a competência no dashboard: a parcela aparece no consumo e na categoria. No planejamento, a fatura aparece na saída de caixa pelo vencimento.
7. Quite a primeira fatura por R$ 33,34, em data válida: saldo R$ 966,66. Consumo permanece o mesmo. Projeção do horizonte que incluía a fatura deve permanecer igual; a fatura sai das pendências. Reenvie a mesma operação: sem segundo débito.
8. Tente cancelar a compra com fatura quitada: deve ser recusado. Estorne a quitação: saldo retorna a R$ 1.000,00 e extrato mantém os dois registros opostos na data original. Cancele a compra com justificativa: histórico preservado e parcelas excluídas dos totais.
9. Teste quitação futura, conta inativa e compra acima do limite: sem efeitos. Inative o cartão: novas compras bloqueadas, quitação de obrigações anteriores e estorno continuam possíveis.
10. Crie financiamento nominal de R$ 100,00 em três parcelas com primeiro vencimento dia 31. Confira divisão de centavos e meses curtos. Pague a primeira por R$ 30,00: saldo R$ 970,00 e total nominal restante R$ 66,66. Estorne: saldo R$ 1.000,00 e restante R$ 100,00. Contrato original permanece.
11. Cancele uma previsão de financiamento; a parcela permanece e sai do restante. Tente excluir fisicamente: deve ser bloqueado. Não chame o total restante de saldo devedor oficial.
12. Refaça navegação de categorias, contas, lançamentos, recorrências e cenários para conferir preservação. Verifique teclado, mensagens, confirmações e layout móvel; tabelas devem rolar internamente. A validação visual ainda não foi executada.
13. Faça ensaio de backup/restauração apenas em ambiente descartável explicitamente autorizado; não restaure dados pessoais para testar.
