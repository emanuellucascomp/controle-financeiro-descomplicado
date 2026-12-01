# Validação da Fase 5

Data: 1º de dezembro de 2026. Escopo autorizado: reservas financeiras e metas, conforme catálogo de módulos. Nenhum banco, volume ou backup pessoal foi usado ou alterado. Relatórios permanecem para a Fase 6.

## Entregas

- Metas com conta vinculada, nome, valor-alvo, prazo opcional, observações e situação. Nome normalizado único por conta. Progresso em BigDecimal/HALF_UP, valor faltante sem ficar negativo e indicação de prazo vencido/meta atingida.
- Histórico imutável de alocação, liberação, identificação de rendimento e estorno. Registra data financeira, instante de gravação, justificativa, chave de operação e vínculo ao original quando corrigido.
- Alocações/liberações em America/Fortaleza na data de hoje. Conta e meta ativas exigidas para reservar mais. Liberação permitida em conta/meta inativa e limitada ao saldo da meta.
- Alocar usa somente saldo livre realizado da conta, incluindo alocações de todas as metas ativas/inativas. Não cria despesa ou movimento bancário. Liberar não cria receita.
- Rendimentos vinculam integralmente um recebimento bancário INCOME já realizado, não estornado e ainda não identificado em reserva alguma. Não geram outra receita ou movimento de caixa. V5 adiciona a categoria Rendimentos se ainda não existir.
- Vínculo de rendimento único por movimento bancário, preservado mesmo após correção. Para redestinar o saldo após desfazer o vínculo, use alocação comum; não identifique o mesmo recebimento novamente.
- Estorno de recebimento bancário bloqueado enquanto houver vínculo de rendimento ativo. Primeiro corrija a reserva, depois a receita. Nenhuma operação da reserva estorna automaticamente o banco.
- Inativação preserva dinheiro reservado e histórico. Conta da meta e abertura bancária protegidas após o primeiro histórico, mesmo com saldo reservado zero ou registros estornados.
- Saldo livre por conta e consolidado em Reservas e Contas; posição de alocação no dashboard. Planejamento e cenários mostram saldo livre projetado sem repetir o patrimônio.
- V5 é a única migration nova. Hashes SHA-256 de V1–V4 conferidos antes/depois e preservados. Mantidos Hibernate validate, CSRF, CSP e bibliotecas locais.

## Resultados reais

| Verificação | Resultado |
| --- | --- |
| Java 21 / testes locais | 155 aprovados; zero falhas, erros ou ignorados |
| `mvnw.cmd package` | Sucesso; 155 testes aprovados e JAR executável gerado |
| MVC / templates | Lista, cadastro, edição, detalhes, alocação, liberação, rendimento e confirmação de estorno renderizados com fixtures sintéticas |
| Formulários | CSRF, chave explícita, PRG, campos inválidos e erros de negócio preservados; saída de usuário escapada |
| Regras financeiras | Saldo livre, limites por conta/meta, inativação, rendimento sem duplicação, correção histórica e proteção de abertura/receita aprovados com mocks |
| verify / PostgreSQL | Falhou antes de iniciar o PostgreSQL: ambiente Docker inválido/inacessível |
| Docker Engine | docker info retorna acesso negado ao pipe dockerDesktopLinuxEngine |
| Migrations / JPA / concorrência reais | Pendentes, não executados |
| Inspeção visual desktop/móvel | Pendente; renderização MVC não equivale a inspeção visual |
| Backup/restauração | Não executados; scripts preservados |

Testes HTTP usam repositórios mockados. Integração não é ignorada: verify falha explicitamente quando o container não inicia. A geração do JAR não comprova funcionamento das migrations ou do banco.

## Modelo e integridade

- reserve_goal guarda a meta, sem saldo bancário paralelo. reserve_movement é a destinação imutável do saldo já representado por bank_account/account_movement.
- Reserved = soma dos movimentos da reserva/conta até a data. Livre = saldo bancário na mesma data − reservado. Metas e contas inativas continuam nas somas.
- ALLOCATE e YIELD positivos; RELEASE negativo; REVERSAL oposto ao original, na data financeira original. O saldo exibido no histórico é o fechamento diário, incluindo correções.
- Estorno de alocação não pode deixar saldo negativo no fechamento de qualquer dia do histórico, mesmo que o saldo atual isoladamente permitisse. Corrija primeiro liberações dependentes. Estorno de liberação exige saldo livre suficiente hoje para recompor a alocação.
- Saídas/ajustes/estornos bancários legítimos não são bloqueados por reservas comuns. Podem deixar saldo livre negativo, que é exibido para revisão. O sistema não oculta a movimentação real nem libera metas automaticamente.
- Rendimentos são identificações de receitas já realizadas. O acumulado de rendimentos é líquido de estornos de vínculo, não de liberações; não deve ser acrescentado ao patrimônio nem interpretado como a parte de rendimento ainda retida.
- Não há exclusão física da meta ou do histórico pela interface. Inative, libere ou corrija por estorno.

## Concorrência e constraints

- Todos os POSTs exigem CSRF e operationId. OperationGuard é executado na mesma transação; falha reverte também a chave.
- Ordem: bloqueio pessimista da meta, depois da conta, antes de calcular saldo livre e gravar o histórico. Metas diferentes disputando a mesma conta são serializadas pelo bloqueio da conta.
- Versão da meta verificada na edição e nos formulários de alocação/liberação/rendimento. Uma configuração alterada em outra janela exige reabrir o formulário.
- Elegibilidade do recebimento é consultada após bloquear a conta. Estorno da receita também bloqueia a conta antes de verificar vínculo ativo. Isso evita vínculo simultâneo com reversão do recebimento.
- Constraints protegem nome normalizado, sinais/tipos, vínculo exclusivo de rendimento a movimento INCOME da mesma conta, operação única, reversão única e original na mesma meta/conta. FK composta também impede trocar a conta de uma meta com histórico via SQL.

Testes PostgreSQL preparados: duas metas concorrendo pelo mesmo saldo livre; repetição da chave; duas metas tentando vincular o mesmo recebimento; correção da alocação e bloqueio/desbloqueio do estorno bancário; rollback e reutilização da chave após insuficiência; preservação de histórico; proteção da abertura; unicidade e FKs. Não chegaram a executar por indisponibilidade do Docker.

## Projeção e limites

O saldo projetado bancário continua sendo saldo atual + receitas pendentes − despesas pendentes − faturas pendentes. A reserva não é entrada nem saída adicional. Livre projetado = saldo projetado − reservado atual, uma vez. A alocação de hoje permanece constante em todos os meses futuros, sem presumir aportes/liberações ou juros. O cenário altera o caixa projetado e recalcula o livre com a mesma alocação.

Para meses passados, o dashboard consulta posição bancária e reservada na data final do mês, com correções retroativas. A primeira abertura da tabela futura continua sendo hoje.

Limites desta fase: uma conta por meta; sem reserva patrimonial fora de conta cadastrada, cotações, cálculo de rentabilidade, rendimentos estimados, aportes agendados, rateio de rendimento entre metas, transferências bancárias automáticas ou migração de meta com histórico. Para valores fora de bancos, use uma conta de caixa já suportada. Para mudar de conta, libere a alocação, faça a transferência real pelo fluxo existente e organize uma nova meta.

## Evidências

Em target/, ignorado pelo Git: phase5-test.log (rodada anterior), phase5-verify.log, phase5-package.log, phase5-preview/, surefire-reports/, failsafe-reports/, phase5-migrations-before.json e phase5-migrations-verified.json. O JAR é controle-financeiro-0.1.0-SNAPSHOT.jar. Pré-visualizações e testes contêm somente dados sintéticos. Inventário: arquivos-fase-5.md.

## Validação manual

Use somente dados fictícios em instalação de teste. Antes de atualizar instalação existente, faça backup e preserve .env e volume. Não remova volumes e não restaure dados pessoais para testar.

1. Restabeleça o Engine, configure JDK 21 e execute `.\mvnw.cmd verify`. Confirme migrations V1–V5 e validação Hibernate no PostgreSQL descartável antes de considerar persistência aprovada.
2. Crie Conta A com R$ 1.000,00, referência em data válida até hoje, e uma meta de R$ 1.000,00 vinculada a ela. A meta inicia em zero; saldo bancário/livre continuam R$ 1.000,00.
3. Aloque R$ 300,00: reservado R$ 300,00, livre R$ 700,00, banco R$ 1.000,00, progresso 30,00%. O extrato não ganha movimentação e receitas/despesas não mudam.
4. Reenvie a mesma operação: nenhum efeito adicional. Abra uma segunda meta na conta e tente alocar R$ 700,01: recusar. A soma das metas deve respeitar o saldo livre desta conta, não o consolidado de outras contas.
5. Libere R$ 100,00: reservado R$ 200,00, livre R$ 800,00, banco R$ 1.000,00. Nenhuma receita é criada. Tente liberar mais que o saldo da meta: recusar sem efeitos.
6. Registre receita de rendimento de R$ 10,10 na Conta A e confirme o recebimento hoje. Banco R$ 1.010,10; uma única receita/movimentação. Vincule esse recebimento à meta: reservado R$ 210,10, livre R$ 800,00. Banco e receitas permanecem iguais após o vínculo.
7. Tente vincular o mesmo recebimento a outra meta e estornar a receita ainda vinculada: ambos devem ser bloqueados. Estorne o vínculo na reserva: reservado R$ 200,00, banco R$ 1.010,10. O mesmo recebimento continua inelegível para outro vínculo; uma alocação comum pode redestinar o saldo livre.
8. Agora estorne a receita em Receitas: banco R$ 1.000,00, livre R$ 800,00, reservado R$ 200,00. A receita volta a ficar pendente conforme a regra existente. Cancele-a se não deverá ocorrer novamente.
9. Tente estornar a alocação original de R$ 300,00 antes de corrigir a liberação de R$ 100,00: recusar por saldo histórico negativo. Corrija primeiro a liberação e depois a alocação. Histórico deve manter originais/opostos e reservado chegar a zero. O banco não muda nessas correções.
10. Mesmo com reserva zerada, tente trocar sua conta e alterar abertura/data da Conta A: bloqueados após histórico. Editar nome, alvo, prazo e situação continua possível, com verificação de versão.
11. Aloque novamente com formulário reaberto. Inative a meta: valor continua reservado e no consolidado. Novas alocações são bloqueadas; liberar e corrigir continuam disponíveis. Repita a preservação com conta inativa.
12. Com reserva formada, registre uma despesa bancária real que reduza a cobertura: o pagamento é preservado, saldo livre negativo é mostrado na conta e na página de reservas. Libere ou corrija a destinação conforme os registros de teste; não apague o gasto real.
13. No planejamento, com banco R$ 1.000,00, reservado R$ 300,00 e despesa pendente de R$ 800,00 no próximo mês, saldo projetado final R$ 200,00 e livre −R$ 100,00. Não somar a reserva ao patrimônio. Simule R$ 100,00 adicionais de receita: saldo com cenário R$ 300,00 e livre R$ 0,00.
14. Confira meses históricos, metas acima de 100%, prazos vencidos, campos inválidos, justificativas, teclado, confirmação de estorno e saída escapada. Reduza a janela para celular e confira menu/tabelas com rolagem interna. A inspeção visual completa ainda está pendente.
15. Preserve o roteiro de backup e faça ensaio de restauração apenas em ambiente descartável explicitamente autorizado; ele não foi executado nesta fase.
