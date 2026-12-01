# Validação da Fase 6

Data: 1º de dezembro de 2026. Escopo autorizado: relatórios, comparação de períodos, evolução mensal e exportação CSV. A Fase 6 é a última fase funcional cadastrada em ModuleCatalog. Nenhum banco, volume ou backup pessoal foi usado ou alterado.

## Entregas

- Relatório por intervalo inclusivo de 1 a 24 meses, desde 1900 até o mês atual. Padrão: janeiro até o mês atual; comparação com intervalo imediatamente anterior de mesma duração.
- Categoria filtra competência/consumo; conta filtra caixa/posições patrimoniais. São filtros independentes e seus rótulos explicam isso. Categorias e contas inativas permanecem disponíveis. IDs inexistentes/negativos e intervalos inválidos são recusados.
- Totais previstos e recebidos, despesas diretas realizadas, parcelas de cartão, consumo total, resultado esperado e resultado com consumo contratado. Cancelados excluídos, sem repetir faturas ou reservas como consumo.
- Comparativo anterior com diferença absoluta e percentual, usando módulo da base anterior; base zero sem divisão. Evolução mensal inclui meses sem atividade.
- Categorias separadas por ID e tipo, inclusive nomes iguais em receitas/despesas. Detalhamento liga lançamentos e parcelas às telas de origem.
- Caixa realizado com saldo anterior, aberturas no período, receitas, pagamentos diretos, faturas, transferências líquidas, ajustes, estornos e reconciliação com o saldo bancário oficial da aplicação.
- Posições mensais bancárias, reservadas e livres no mesmo corte. No mês atual, corte em hoje; nunca presumir valores futuros como caixa realizado. Meses futuros continuam em Planejamento.
- Dois gráficos Chart.js locais com tabelas equivalentes: competência/consumo e saldo bancário/reservado/livre.
- CSVs de competência, caixa e mensal com filtros da consulta, nomes determinísticos e IDs pertinentes. Exportação é somente leitura, com attachment, text/csv UTF-8, no-store e nosniff.
- Configurações e rodapé atualizados para Fase 6; comentário do domínio backup corrigido para apontar aos scripts já existentes desde a fundação. Nenhum endpoint de restauração foi criado.

## Resultados reais

| Verificação | Resultado |
| --- | --- |
| Java 21 / testes locais | 191 aprovados, zero falhas, erros ou ignorados |
| `mvnw.cmd package` | Sucesso; 191 testes aprovados e JAR executável gerado |
| MVC e templates | Relatório, filtros válidos/inválidos, tabelas, links e três downloads renderizados/exercitados com fixtures sintéticas |
| Segurança web | CSP/recursos locais preservados; saída HTML escapada; exportações sem mutação por GET; POST não implementado |
| Regras financeiras | Comparação, competência versus caixa, centavos, cancelamentos, faturas, transferências, estornos, reservas e corte atual aprovados com mocks |
| CSV | BOM/UTF-8, aspas, separadores, quebras, números negativos, prefixos de fórmula, cabeçalhos de download e nomes/filtros aprovados |
| Conferência CSV com Python csv/Decimal | Colunas consistentes e totais do detalhamento iguais ao resumo mensal; escopos preservados |
| JavaScript | node --check de reports.js aprovado |
| Migrations | V1–V5 preservadas por SHA-256; nenhuma migration V6 necessária para consulta |
| verify / Testcontainers | Falhou antes de iniciar PostgreSQL: ambiente Docker inválido/inacessível |
| Docker Engine | docker info retorna acesso negado ao pipe dockerDesktopLinuxEngine |
| PostgreSQL / JPA / consultas / concorrência reais | Pendentes, não executados |
| Gráficos, layout móvel e CSV em planilhas reais | Inspeção visual/abertura pendentes; MVC e sintaxe JS não substituem essa verificação |
| Backup/restauração reais | Pendentes; scripts preservados |

Os testes HTTP sem banco usam repositórios mockados. A falha de integração não é ignorada, nem a geração do JAR é apresentada como prova de funcionamento do PostgreSQL.

## Definições financeiras

- Receitas previstas = soma das previsões não canceladas na competência. Recebidas = valores efetivos das receitas realizadas nessa competência, independentemente da data financeira do recebimento.
- Despesas previstas/contratadas = previsões diretas não canceladas + parcelas ativas de cartão na competência da fatura. Consumo total = despesas diretas realizadas + parcelas ativas de cartão. O cartão é consumo contratado, quitado ou não.
- Resultado com consumo contratado = receitas recebidas na competência − consumo total. Resultado esperado = receitas previstas − despesas previstas/contratadas. Nenhum desses valores é o saldo bancário.
- Competência e caixa podem cair em meses distintos. A conta selecionada não elimina compras de cartão, porque elas não possuem conta pagadora definida até a quitação. A categoria selecionada não filtra caixa, pois faturas, transferências e aberturas não são nova receita/despesa de consumo.
- Caixa usa account_movement na data financeira, com a natureza original para classificar estornos. Mantém original e oposto. Transferências se anulam no consolidado; com uma conta filtrada, o efeito nessa conta permanece.
- Contas abertas durante o intervalo acrescentam saldo inicial como patrimônio introduzido, não como receita. Isso explica mudanças de saldo que não estão nas movimentações.
- Reconciliação = saldo bancário no corte − (saldo anterior + aberturas + variação líquida dos movimentos). Uma diferença é exibida sem ajuste automático. Saldos mensais são consultados pela mesma regra de AccountService.balance e não escondem divergência para forçar conciliação.
- Reservas são parte do banco: livre = banco − reservado na mesma data. Nenhuma alocação ou identificação de rendimento cria outra entrada. Inativos continuam nas posições.
- A comparação usa igual número de meses, sem ajuste automático por quantidade de dias decorridos no mês atual. Por isso a tela informa que ele pode estar incompleto. Para resultado anterior negativo, o percentual usa denominador absoluto; anterior zero aparece como Sem base.

## Leitura e consistência

ReportService usa transação readOnly com REPEATABLE_READ. Consulta lançamentos/parcelas na competência, movimentos no intervalo e aberturas/posições da conta. Não possui operação de gravação ou chamada a OperationGuard. A exportação serializa o relatório montado no mesmo snapshot. Não modifica V1–V5, banco pessoal ou scripts de manutenção.

As consultas novas usam parâmetros para período, categoria e conta e EntityGraph para os vínculos necessários. O limite de 24 meses mantém a consulta doméstica controlada; o detalhamento é carregado em memória e não possui paginação. Filtros de categoria/conta válidos são verificados antes de apresentar resultados; erro de formulário preserva os campos, sem exportar arquivo parcial como se fosse válido.

O teste PostgreSQL preparado registra receitas, despesas, transferência, cartão quitado e reserva em dados sintéticos isolados. Confere os relatórios por categoria/conta, reconciliação, exportações e contagens de financial_entry, account_movement, reserve_movement e financial_operation antes/depois das leituras. Não chegou a executar por falta do Engine.

## Formato e tratamento do CSV

UTF-8 com BOM, delimitador ponto e vírgula, CRLF entre registros e todas as células entre aspas; aspas internas são duplicadas. Dinheiro é BigDecimal com duas casas e vírgula decimal, sem agrupamento. Datas são ISO. Realização direta ausente fica vazia; cartão contratado possui coluna própria. O CSV de caixa inclui posições inicial/final e mantém a natureza original dos estornos.

Descrições e outros textos com início potencialmente interpretável como fórmula, inclusive variantes Unicode ou controles/espaços iniciais, recebem prefixo apóstrofo/tabulação dentro da célula. Valores numéricos tipados, inclusive negativos, mantêm a representação monetária. Essa escolha segue defesa em camadas para consulta humana, baseada na [orientação OWASP sobre CSV Injection](https://community.owasp.org/attacks/CSV_Injection). Não há garantia universal para todo leitor ou regravação de CSV; o prefixo altera os dados textuais e pode afetar importações programáticas. A abertura/regravação em Excel/LibreOffice não foi ensaiada neste ambiente. CSV não é um backup restaurável.

## Evidências

Em target/, ignorado pelo Git: phase6-test.log, phase6-verify.log, phase6-package.log, phase6-preview/ (HTML e CSV sintéticos), phase6-csv-check.json, phase6-migrations-before.json, phase6-migrations-verified.json, surefire-reports/ e failsafe-reports/. JAR: controle-financeiro-0.1.0-SNAPSHOT.jar. Inventário: arquivos-fase-6.md.

## Validação manual

Use instalação descartável e dados fictícios. Preserve .env, volumes e backups pessoais. Não restaure a instalação pessoal para testar.

1. Restabeleça o Engine e execute `.\mvnw.cmd verify` com Java 21. Confirme Flyway V1–V5, Hibernate validate, consultas de relatório e testes de concorrência reais antes de considerar persistência aprovada.
2. Crie Conta A com R$ 1.000,00 de abertura no primeiro dia do mês anterior e Conta B com R$ 200,00 de abertura hoje. Consulte Relatórios no mês atual: R$ 1.000,00 anteriores e R$ 200,00 de abertura introduzida, sem tratar a abertura como receita.
3. Na competência atual, registre receita prevista R$ 200,00 e receba R$ 210,00 hoje; despesa prevista R$ 100,00 e pague R$ 90,00 hoje. Adicione receita pendente R$ 30,00 e despesa pendente R$ 40,00. Pendências não entram no caixa.
4. Cadastre cartão com fechamento 31 e vencimento 5. Compre R$ 100,00 em três parcelas. Confira R$ 33,34 / R$ 33,33 / R$ 33,33. Atribua a primeira fatura ao mês atual; no fechamento, justifique o ajuste conforme a regra já implementada. Quite a primeira integralmente hoje pela Conta A.
5. Sem filtro de categoria/conta: receitas previstas R$ 230,00, recebidas R$ 210,00, despesas previstas/contratadas R$ 173,34, consumo total R$ 123,34 e resultado R$ 86,66. A quitação de R$ 33,34 entra no caixa, sem repetir o consumo.
6. Transfira R$ 50,00 da A para B e aloque R$ 200,00 numa reserva da A. Banco consolidado R$ 1.286,66; reservado R$ 200,00; livre R$ 1.086,66. Transferências líquidas consolidadas zero, sem consumo adicional e sem débito de alocação.
7. Filtre Conta B: saldo R$ 250,00, com R$ 200,00 de abertura e R$ 50,00 de transferência. O consumo por competência não muda. Filtre uma categoria de despesa: a competência muda, o caixa permanece íntegro conforme a conta selecionada.
8. Estorne um pagamento direto. Confira original/oposto na data financeira original, saída direta líquida corrigida e previsão reaberta. Estorne uma quitação de fatura: consumo do cartão permanece, caixa corrige. Não apagar registros.
9. Consulte um intervalo com meses sem atividade e confira linhas zeradas de competência e posições bancárias históricas. Compare com intervalo anterior da mesma duração. Base zero deve mostrar Sem base; anterior negativo deve usar seu módulo no percentual.
10. Cadastre em dados separados uma despesa de competência anterior paga no mês atual. Ela deve entrar no consumo do mês de competência e no caixa do mês de pagamento.
11. Exporte os três CSVs com filtros. Confira nomes, IDs dos filtros no resumo, acentos, datas ISO, duas casas, separador, totais, negativos e descrições com aspas/ponto e vírgula/quebras de linha. Textos iniciados por =, +, -, @ e variantes devem permanecer texto. Abra e regrave somente fixtures sintéticas na planilha de teste para validar o comportamento do leitor.
12. Teste intervalo invertido, acima de 24 meses, mês futuro, IDs inexistentes e mês malformado: preservar filtros com mensagem; exportação inválida não deve entregar CSV válido. GETs não criam registros e POST de relatórios não é suportado.
13. Confira os dois gráficos, tabelas equivalentes, teclado, zoom e layout móvel com rolagem interna. Essa inspeção completa ainda está pendente.
14. Revalide os fluxos das Fases 2–5 e os healthchecks. Faça backup, cópia externa e ensaio de restauração apenas no ambiente descartável explicitamente autorizado, com confirmação e aplicação parada. Esses ensaios não foram executados nesta fase.

## Encerramento do roteiro

A Fase 6 encerra as funcionalidades previstas no catálogo de seis fases; nenhum módulo de navegação permanece como placeholder. Isso não significa que a instalação foi homologada para dados pessoais.

Ainda faltam: Docker/PostgreSQL operacional, verify real sem falha, revisão visual desktop/móvel e dos gráficos, abertura dos CSVs nos leitores-alvo, build/healthchecks do Compose, persistência e ensaio autorizado de backup/restauração. São atividades de validação e operação, não uma Fase 7 já definida. Exposição externa continua exigindo um novo projeto de autenticação e segurança.
