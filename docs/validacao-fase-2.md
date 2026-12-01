# Validação da Fase 2

Data: 1º de dezembro de 2026. Somente a Fase 2 foi implementada. Nenhum banco, volume ou backup pessoal foi alterado.

## Entregas

- Categorias iniciais de receitas/despesas por Flyway; cadastro, edição e inativação. Nomes únicos por tipo; mudança de tipo bloqueada após uso.
- Contas com abertura, referência, tipo e situação; saldo individual/consolidado, extrato ordenado, ajustes justificados e estornos.
- Receitas/despesas com descrição, previsão, categoria, conta, vencimento/recebimento, competência, responsável, forma de pagamento e observações.
- Confirmação de realização com valor efetivo diferente da previsão; edição apenas de pendentes; cancelamento e exclusão protegida pelo histórico.
- Transferências e estornos atômicos, sem gerar consumo artificial.
- Dashboard por mês/ano, com saldos, previsto/realizado, pendências, resultado, projeção, comprometimento da renda, déficit, vencimentos e atrasos.
- Gráficos locais Chart.js de previsto versus realizado e despesas previstas por categoria.

## Verificações executadas

| Verificação | Resultado |
| --- | --- |
| Compilação Java 21 | Sucesso |
| `mvnw.cmd package` | Sucesso; JAR executável gerado |
| Testes unitários, MVC e HTTP sem banco | **70 testes aprovados**, sem falhas, erros ou testes ignorados |
| Formulários financeiros | Templates renderizados; CSRF presente; validação preserva campos; chave de operação obrigatória; PRG após sucesso |
| Valores e saldo | Testes de abertura, corte, saldo consolidado incluindo inativos e datas inválidas aprovados |
| Liquidação / estorno | Valor efetivo diferente do previsto, sinais de caixa, repetição, reabertura e proteção do histórico aprovados em testes unitários |
| Transferências | Dois movimentos opostos, ordem dos bloqueios, estorno e prevenção de repetição aprovados em testes unitários |
| Projeção | Sem dupla contagem, incluindo atrasados, cancelados excluídos, períodos futuros e saldo histórico aprovados |
| Layout | Seis telas em desktop (1440 px) e móvel (390 px), sem overflow horizontal da página; menu móvel abre em todas |
| Chart.js | Dois gráficos renderizados no dashboard em desktop e móvel |
| Compose | Configuração validada com `.env.example` e `config --quiet` |
| `mvnw.cmd verify` | 70 testes locais passam e JAR é gerado; etapa Testcontainers falha antes de iniciar PostgreSQL |
| Build Docker | Tentado; Engine retorna HTTP 500 no `_ping` |
| Migrations/JPA/concorrência com PostgreSQL real | **Pendente** por indisponibilidade do Engine |
| Backup e restauração reais | **Pendente**; scripts da Fase 1 preservados |

O teste de integração permanece obrigatório: ele não é ignorado quando Docker está indisponível. `verify` termina com falha explícita, evitando apresentar integração não executada como aprovada. O teste HTTP de inicialização usa repositórios mockados e valida a camada web, sem validar persistência.

Os testes Testcontainers preparados cobrem Flyway/Hibernate, liquidação e reenvio, estorno/reliquidação, transferências e sua reversão, rollback da chave após falha e duas confirmações concorrentes com a mesma chave. Esses cenários PostgreSQL não chegaram a executar neste ambiente.

## Modelagem e decisões

- Nova migration `V2__controle_financeiro_basico.sql`; V1 preservada.
- `category`, `bank_account`, `financial_entry`, `account_transfer`, `account_movement` e `financial_operation`.
- Dinheiro `BigDecimal` / `NUMERIC(19,2)` / `HALF_UP`; competência como primeiro dia do mês; `LocalDate` e relógio injetado em `America/Fortaleza`.
- Saldo = abertura + soma de movimentações realizadas até a data. Não existe saldo paralelo atualizado manualmente.
- Chave UUID persistente e gravações na mesma transação; locks nos lançamentos e contas; duas contas sempre bloqueadas por ID crescente.
- Estornos criam movimentação oposta na data financeira original e mantêm vínculo ao registro anterior. Corrigem também a visão histórica; não representam automaticamente uma devolução em outra data.
- Saldo inicial fica bloqueado após qualquer histórico; ajustes não alteram receitas/despesas de consumo.
- Saldos negativos permitidos para representar a realidade. Contas inativas continuam no consolidado.
- Lançamentos com histórico não são excluídos; previsões sem histórico podem ser excluídas com confirmação.
- Dashboard separa competência e caixa. A projeção inclui pendências até o fim do horizonte, inclusive atrasadas; meses passados exibem saldo histórico.
- Não foram antecipados recorrências, simulações, cartões, financiamentos, reservas ou relatórios da Fase 3 em diante.

## Evidências locais

Ignoradas pelo Git, em `target/`:

- `phase2-test.log`: testes locais.
- `phase2-package.log`: empacotamento aprovado.
- `phase2-verify.log`: tentativa completa com falha de infraestrutura no Testcontainers.
- `surefire-reports/` e `failsafe-reports/`: relatórios Maven.
- `phase2-preview/`: templates renderizados com fixtures exclusivamente sintéticas.
- `phase2-visual-check.json` e `phase2-*-desktop.png` / `phase2-*-mobile.png`: inspeção visual.
- `controle-financeiro-0.1.0-SNAPSHOT.jar`: executável.

## Validação manual

Faça este roteiro com dados fictícios em uma instalação de teste. Não altere registros pessoais para reproduzir os valores abaixo.

1. Restabeleça o Docker Engine e confirme `docker info`. Com JDK 21, execute `.\mvnw.cmd verify`.
2. Se já houver dados, gere backup antes de atualizar. Preserve `.env` e o volume. Em instalação nova, copie `.env.example` para `.env` e configure a senha.
3. Execute `docker compose up -d --build`. Confirme os healthchecks e abra `http://localhost:8080`.
4. Confira as categorias iniciais. Crie uma categoria, edite-a e inative-a. Verifique que categorias inativas não podem ser selecionadas para novos lançamentos.
5. Crie **Conta A** com R$ 1.000,00 e **Conta B** com R$ 0,00, referência no começo do mês atual.
6. Cadastre uma receita prevista de R$ 200,00 e despesa prevista de R$ 100,00 para a Conta A, no mês atual. Antes de realizar, saldo consolidado deve continuar em R$ 1.000,00.
7. Confirme a receita com **R$ 210,00** e a despesa com **R$ 90,00**, em datas entre a abertura e hoje. Saldo consolidado: **R$ 1.120,00**. Resultado realizado da competência: **R$ 120,00**; previsão original: R$ 200,00 de receitas e R$ 100,00 de despesas.
8. Transfira R$ 50,00 da A para B. Confira **A = R$ 1.070,00**, **B = R$ 50,00**, consolidado **R$ 1.120,00**, sem nova receita/despesa.
9. Estorne a transferência e confira **A = R$ 1.120,00**, **B = R$ 0,00**, com os registros originais e opostos no extrato.
10. Tente alterar o saldo inicial da Conta A: deve estar bloqueado. Registre ajuste positivo de R$ 10,00 com justificativa; confira o saldo e estorne o ajuste para retornar ao anterior.
11. Estorne o pagamento da despesa: a conta volta a R$ 1.210,00 e a despesa fica pendente pelo previsto de R$ 100,00. A projeção passa a R$ 1.110,00, sem novas pendências. Confira que não é possível excluir esse histórico; cancele ou realize novamente.
12. Teste filtros de competência, conta, categoria e status. Uma despesa pendente vencida antes de hoje deve aparecer como atrasada; uma paga não deve.
13. Teste valores inválidos, data de realização futura, data anterior à abertura e transferência para a própria conta. Os dados devem ser recusados sem alterar o saldo.
14. Atualize após uma confirmação e tente realizá-la novamente: o saldo não pode ser movimentado novamente. Os testes PostgreSQL também devem confirmar o reenvio da mesma chave em paralelo.
15. Reduza a largura para celular; abra o menu, navegue pelos formulários e role as tabelas dentro de seus contêineres.
16. Use apenas `docker compose stop/start` ou `down/up` sem `-v` para verificar persistência. Gere e copie um backup para fora do computador.

Não remova volumes nem use `docker compose down -v` para esta validação.
