# Diretrizes do projeto

## Escopo e fases

Implemente somente a fase autorizada pelo usuário. A Fase 1 é fundação; módulos futuros são placeholders explícitos. Ao terminar, compile, execute os testes possíveis, documente resultados reais, arquivos alterados, limitações e validação manual. Aguarde autorização para a próxima fase.

## Arquitetura

- Java 21; Spring Boot; monólito modular organizado por domínio em `br.com.descomplicado.financas`.
- MVC + Thymeleaf. Sem SPA, microserviços ou API REST separada.
- Injeção por construtor. Controllers pequenos; regras e transações em serviços; DTOs validados para formulários.
- PRG para operações de formulário bem-sucedidas. Erros de validação devem preservar os campos e mensagens.
- Evite abstrações genéricas sem necessidade. Não antecipar implementação de todos os domínios.
- Interface pt-BR, responsiva, acessível, fragments reutilizáveis, bibliotecas locais com versões e licenças.

## Integridade financeira

- `BigDecimal` exclusivamente para dinheiro. Nunca `double`/`float` em cálculo financeiro.
- Persistir valores em `NUMERIC(19,2)`; `HALF_UP` explícito; BRL.
- Datas financeiras `LocalDate`; competência mês/ano persistida no primeiro dia do mês. Usar `Clock` injetado com `America/Fortaleza`.
- Separar previsto, realizado, consumo e fluxo de caixa.
- Saldo = abertura + movimentações efetivas posteriores ao corte. Definir política para retroatividade.
- Transferências geram duas movimentações atômicas e não entram em receitas/despesas.
- Compras de cartão compõem consumo por competência/categoria; quitação da fatura só movimenta caixa.
- Distribuir resíduos de centavos de modo determinístico, preservando o total das parcelas.
- Ajustar dias inexistentes ao último dia do mês. Compra no fechamento entra na próxima fatura por padrão; permitir ajuste rastreável.
- Projeção atual = saldo atual + entradas pendentes - saídas pendentes no horizonte. Para meses futuros, projetar abertura incluindo meses intermediários.
- Reservas vinculadas são alocação do patrimônio existente; não somar duas vezes. Distinguir saldo livre de reservado.
- Rendimentos só podem virar receita uma vez, com vínculo à movimentação bancária quando aplicável.
- Recorrências: identidade única por ocorrência, recuperação no startup e preservação do histórico ao alterar ocorrências futuras.
- Total nominal de parcelas restantes nunca deve ser chamado de saldo devedor oficial.
- Registro realizado exige reversão/estorno rastreável; não apagar seu histórico.
- Aplicar `@Transactional`, constraints, chave de operação e controle de concorrência em operações financeiras.
- Liquidação integral por lançamento/fatura no modelo inicial; pagamentos parciais exigem modelagem aprovada.

## Banco e infraestrutura

- Flyway é a única autoridade do schema. Nunca editar migrations aplicadas; criar nova migration.
- Hibernate sempre `ddl-auto=validate`. Nunca `create`, `create-drop` ou `update` para dados pessoais.
- Manter volume persistente, nome Compose estável, porta somente loopback e banco sem porta publicada.
- Não remover volumes, bancos, dados ou backups sem autorização explícita.
- Nunca executar `docker compose down -v` como manutenção rotineira.
- Não versionar `.env`, credenciais, dumps ou dados pessoais.
- Não modificar versão principal do PostgreSQL sobre volume existente sem migração planejada.

## Segurança

- CSRF habilitado em todos os formulários mutáveis. GET não altera estado.
- Escapar saídas com Thymeleaf; não renderizar conteúdo de usuário com `th:utext`.
- Confirmar exclusões e restaurações. Sem endpoint público de restauração.
- Sem senhas bancárias, números completos de cartão ou conteúdo financeiro sensível nos logs.
- Antes de exposição externa, exigir novo projeto de autenticação e segurança.
- Preservar CSP e recursos locais; testar alterações de política.

## Testes e backup

- JUnit 5 e Mockito para regras; MVC para formulários/CSRF; Testcontainers PostgreSQL para integração real.
- `./mvnw test` para testes sem Docker; `./mvnw verify` inclui integração e exige Docker operacional.
- Testes nunca usam o banco ou volume pessoal. Não ocultar integração não executada como aprovada.
- Priorizar regras financeiras listadas no pedido original conforme cada fase implementada.
- Backups binários via `pg_dump` em arquivo e `docker compose cp`; não usar pipeline/redirecionamento PowerShell para dados binários.
- Restauração exige confirmação explícita, validação do arquivo, aplicação parada e transação única.
- Registrar limitações e ensaiar restauração apenas em ambiente descartável autorizado.

## Estado após a Fase 2

- Categorias, contas, receitas, despesas, extratos, ajustes, transferências e dashboard inicial estão implementados. Não substituir essas telas por placeholders.
- `financial_entry` guarda previsão e estado; `account_movement` é o histórico imutável de caixa. Não introduzir saldo bancário mutável paralelo ao histórico.
- `financial_operation` e `OperationGuard` garantem idempotência dentro da transação. A mesma chave/action representa a mesma operação. Formulários POST exigem explicitamente a chave, além de CSRF.
- Bloquear a conta com `PESSIMISTIC_WRITE` antes de gravar movimentações; bloquear lançamento antes de liquidar/estornar; transferências bloqueiam contas em ordem crescente de ID.
- Após a primeira movimentação, saldo inicial/data ficam protegidos, inclusive depois de estorno. A abertura é o começo do dia e o corte é inclusivo.
- Estornos corrigem a data original e apontam para a movimentação original; não apagar ou editar o histórico. Não confundir correção com devolução efetiva em data posterior.
- Inativação de conta não a remove do consolidado. Estornos permitem contas inativas; novos movimentos exigem conta ativa.
- Categoria tem unicidade por nome normalizado e tipo e FK composta protege o tipo dos lançamentos.
- Projeção do dashboard inclui pendências anteriores até o fim do horizonte e exclui realizados/cancelados. Meses passados usam saldo histórico. O módulo de planejamento completo continua reservado à Fase 3.
- Preservar a migration V1. V2 contém a modelagem básica e as categorias iniciais; próximas mudanças de schema exigem migrations novas.
- Testes MVC usam fixtures sintéticas; testes de inicialização sem banco usam repositórios mockados. Eles não substituem o teste real PostgreSQL via Testcontainers.
- O ambiente registrou HTTP 500 no Docker Engine; consultar `docs/validacao-fase-2.md` para o estado das validações. Não afirmar que o PostgreSQL ou os ensaios de backup foram aprovados sem execução real.

## Estado após as Fases 3 e 4

- Planejamento e recorrências são funcionais; não substituir por placeholders. V3 guarda regra e identidade única da ocorrência. Edição da regra afeta apenas ocorrências ainda não geradas; existentes são corrigidas individualmente. Recuperação no startup e diariamente às 00h05 de Fortaleza, horizonte atual + 11 meses.
- Cartões e financiamentos são funcionais na Fase 4. V4 adiciona cartões, compras, parcelas, faturas, contratos e vínculos ao histórico existente. Não editar V1–V4 após aplicação.
- Parcela de cartão é consumo na competência da fatura; quitação é somente caixa, com AccountMovement.Kind.INVOICE e invoice_id, nunca uma segunda despesa. Dashboard distingue consumo contratado, despesas pagas diretamente e caixa.
- Operações do cartão bloqueiam cartão antes de fatura e conta. Consultar cardId da fatura como escalar antes dos locks, evitando uma entidade com estado antigo no contexto JPA. Quitação integral calculada no servidor; estorno preserva data original e vínculo.
- Compra só é cancelada como correção justificada se todas as faturas estiverem abertas. Não apagar compra/parcelas. Devoluções posteriores, rotativo, créditos e pagamentos parciais não estão modelados.
- Fechamento e vencimento do cartão ficam protegidos após gerar fatura. Compra no fechamento vai à próxima fatura; ajuste rastreável limitado a um mês e sem fechamento anterior à compra. Conta/cartão inativo não elimina obrigações existentes.
- Installments distribui os resíduos nas primeiras parcelas e preserva o total. Financiamentos geram financial_entry de despesa com financing_id e número de parcela único. Não duplicar seus compromissos em outra projeção.
- Contrato original preservado; total nominal restante soma previsões pendentes atuais. Nunca chamar de saldo devedor oficial ou valor de antecipação. Sem SAC/Price ou renegociação em lote nesta fase.
- Exclusão física de ocorrência de recorrência ou parcela de financiamento é bloqueada. Use cancelamento e estorno.
- 121 testes locais passaram. verify falhou antes do PostgreSQL por Docker inacessível; migrations/JPA/concorrência reais e revisão visual completa permanecem pendentes. Consultar docs/validacao-fase-3.md e docs/validacao-fase-4.md. Nenhum banco ou volume pessoal foi usado para teste.
- Reservas e relatórios continuam reservados às Fases 5/6. Aguardar autorização da próxima fase.

## Estado após a Fase 5

- Reservas e metas são funcionais; não substituir por placeholder. Relatórios continuam reservados à Fase 6, aguardando autorização.
- V5 adiciona reserve_goal/reserve_movement e a categoria Rendimentos. V1–V4 preservadas por comparação de hash. Não editar migrations aplicadas.
- Reserva é destinação do saldo bancário existente, não patrimônio adicional. Saldo livre = saldo bancário − soma das alocações; incluir metas e contas inativas. Não manter outro saldo bancário mutável.
- Alocação/liberação comum usa a data de hoje em Fortaleza. Mais alocações exigem meta/conta ativas e saldo livre suficiente na mesma conta. Liberação e correção continuam em inativos. Não bloquear pagamentos reais por alocação: indicar cobertura insuficiente/saldo livre negativo.
- Histórico de alocação imutável; estorno oposto, justificado, vinculado e na data original. Validar todos os fechamentos diários após a correção; estorno de liberação exige saldo livre atual para recompor reserva.
- Metas diferentes disputam o mesmo saldo: bloquear meta, depois conta, antes de calcular livre/gravar. Formulários de edição e alocação/liberação/rendimento verificam versão; POST exige CSRF e operationId. OperationGuard permanece na mesma transação.
- Rendimentos apenas identificam e alocam recebimentos INCOME já realizados da mesma conta. Não gerar nova receita ou crédito. source_movement_id é único, inclusive após estorno de vínculo. Não ratear nem reutilizar a identificação; redestinação posterior usa alocação comum.
- Antes de estornar recebimento vinculado a rendimento, estornar o vínculo na reserva. Elegibilidade e vínculo ativo são consultados após lock da conta; preservar compatibilidade com EntryService.reverse. Nenhuma operação de reserva estorna automaticamente o caixa.
- Conta da meta e abertura bancária protegidas após primeiro histórico de alocação, mesmo zerado/estornado. Inativar não remove alocações. Sem exclusão física pela interface.
- Planejamento mantém a alocação atual constante no horizonte; livre projetado = projeção bancária − reservado atual uma única vez. Dashboard histórico consulta reservas no mesmo corte do banco.
- 155 testes locais aprovados; verify falha antes do PostgreSQL por Docker inacessível. Migrations/JPA/concorrência reais, inspeção visual completa e backup/restauração continuam pendentes. Ver docs/validacao-fase-5.md. Nenhum banco ou volume pessoal foi usado para testes.

## Estado após a Fase 6

- Roteiro funcional de seis fases implementado no código. Relatórios são funcionais; não há placeholders na navegação. Não inferir Fase 7 ou exposição externa. Consultar docs/validacao-fase-6.md para o encerramento e pendências de homologação.
- ReportService é readOnly/REPEATABLE_READ. Relatórios e exportações não chamam operações de gravação ou OperationGuard. Não gerar nova migration para consultas; V1–V5 preservadas.
- Intervalo inclusivo de 1 a 24 meses até o mês atual; comparação imediatamente anterior de mesma duração. Mês atual usa corte de caixa em hoje. Meses futuros ficam no Planejamento.
- Categoria filtra competência/consumo, conta filtra caixa/posições. Manter escopos independentes e explícitos; verificar IDs válidos. Inativos continuam disponíveis/incluídos.
- Consumo total = despesas diretas realizadas + parcelas ativas de cartão por competência de fatura. Quitação é somente caixa. Rendimentos vinculados a reservas não geram outra receita. Cancelados fora do consumo.
- Reconciliação do caixa inclui saldo anterior e aberturas de contas no período separadas das receitas; movimentos incluem estornos pela natureza original. Transferências se anulam no consolidado. Diferença é exibida, nunca corrigida automaticamente pelo relatório.
- Saldos bancários mensais usam AccountService.balance; reservado no mesmo corte; livre = banco − reservado, sem somar reservas ao patrimônio. Comparações percentuais usam módulo da base anterior e são indefinidas quando ela é zero.
- CSV: UTF-8 BOM, ponto e vírgula, CRLF, aspas duplicadas, valores BRL de duas casas e datas ISO. Textos com prefixo de fórmula recebem apóstrofo/tabulação; números monetários tipados não recebem prefixo. Não prometer compatibilidade universal com planilhas nem tratar CSV como backup.
- Downloads somente GET, attachment/no-store/nosniff; nomes usam tipo, período e IDs pertinentes. Não aceitar caminho ou nome de arquivo livre. Gráficos usam bibliotecas locais e somente conversão numérica para desenho; totais financeiros no servidor.
- 191 testes locais aprovados; verify falha antes do PostgreSQL por Docker inacessível. Continuam pendentes consultas/migrations/JPA/concorrência reais, inspeção visual e de leitores CSV, Compose/healthchecks e backup/restauração. Nenhum dado pessoal foi usado para teste.
