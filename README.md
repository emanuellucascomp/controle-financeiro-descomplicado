# Controle Financeiro Descomplicado

Aplicação web local de gerenciamento financeiro doméstico, em português do Brasil, com renderização server-side.

## Estado da implementação

**Fase 6 — Relatórios e exportações implementados no código.** As seis fases funcionais registradas no catálogo estão implementadas: fundação, controle básico, planejamento/recorrências, cartões/financiamentos, reservas e relatórios. A Fase 6 é a última desse roteiro; a validação operacional final continua pendente.

**191 testes locais aprovados** com Java 21; `mvnw.cmd package` concluído e JAR executável gerado. O `verify` falhou antes de iniciar PostgreSQL pelo Testcontainers porque o Docker Engine continua inacessível. Migrations V3–V5, mapeamentos JPA, consultas e concorrência real precisam de execução em PostgreSQL descartável, além da revisão visual e do ensaio autorizado de backup/restauração. Nenhum banco ou volume pessoal foi alterado. Veja [validação da Fase 6](docs/validacao-fase-6.md) e [arquivos da Fase 6](docs/arquivos-fase-6.md). Históricos: [Fase 5](docs/validacao-fase-5.md), [Fase 4](docs/validacao-fase-4.md), [Fase 3](docs/validacao-fase-3.md).

## Stack e arquitetura

Java 21 LTS, Spring Boot 3.5.16, MVC, Thymeleaf, Spring Data JPA/Hibernate, PostgreSQL 17.7, Flyway, Jakarta Validation, Spring Security (CSRF), Bootstrap 5.3.8, Bootstrap Icons 1.13.1, Chart.js 4.5.1, Maven Wrapper 3.9.11, JUnit 5, Mockito e Testcontainers.

Monólito modular por domínio. Controllers retornam templates; DTOs validam formulários; serviços aplicam regras e transações; repositórios cuidarão da persistência. Não há SPA ou API REST separada. Arquivos visuais ficam em `static/vendor`, com licenças; a execução não depende de CDN. O build inicial requer internet para imagens e dependências.

```text
.mvn/wrapper/                 Maven Wrapper
src/main/java/br/com/descomplicado/financas/
  config/                     Segurança, relógio e configuração
  shared/                     Navegação, erros e registro técnico
  dashboard/ transaction/ account/ category/  Controle básico
  planning/ recurrence/        Planejamento, cenários e recorrências (Fase 3)
  creditcard/ installment/ financing/  Compras, faturas e contratos (Fase 4)
  reserve/                    Metas e alocação do patrimônio (Fase 5)
  report/                     Comparativos, evolução e CSV (Fase 6)
  backup/                     Documentação dos procedimentos via scripts (Fase 1)
src/main/resources/
  db/migration/               Migrations versionadas
  templates/                  Páginas e fragments Thymeleaf
  static/                     CSS, JavaScript e bibliotecas locais
src/test/java/                Testes unitários, MVC e PostgreSQL
scripts/                      Backup e restauração PowerShell
compose.yaml                  Aplicação e PostgreSQL
Dockerfile                    Build multi-stage Java 21
```

## Pré-requisitos

- Windows com Docker Desktop iniciado, engine Linux e Docker Compose v2.
- PowerShell 5.1 ou superior para os scripts.
- Para executar Maven no Windows: JDK 21 e `JAVA_HOME` apontando para ele. Maven global não é necessário.
- Porta 8080 livre. Não é necessário instalar PostgreSQL no Windows.

## Configuração

Na raiz do projeto:

```powershell
Copy-Item .env.example .env
notepad .env
```

Defina uma senha forte em `POSTGRES_PASSWORD`. Não versione `.env` ou backups.

| Variável | Uso |
| --- | --- |
| `POSTGRES_DB` | Nome do banco; padrão `financas` |
| `POSTGRES_USER` | Usuário; padrão `financas` |
| `POSTGRES_PASSWORD` | Senha obrigatória |
| `APP_PORT` | Porta local da aplicação; padrão `8080` |
| `JAVA_OPTS` | Memória da JVM; padrão `-Xms128m -Xmx512m` |

Use nomes simples para banco/usuário (letras, números e sublinhado). Se a senha contiver `$`, use aspas simples no `.env` para evitar interpolação. As variáveis de inicialização do PostgreSQL só criam usuário, senha e banco no primeiro uso de um volume vazio. Alterar `.env` não modifica credenciais de um banco existente.

## Executar

```powershell
docker compose up -d --build
docker compose ps
```

Abra **http://localhost:8080**. Aguarde os healthchecks. A porta é publicada somente em `127.0.0.1`; PostgreSQL não publica portas e o banco usa uma rede interna compartilhada com a aplicação. A aplicação também usa uma rede bridge para permitir a publicação da porta no host. Não exponha esta versão sem autenticação à rede externa. Na execução Docker, o servidor escuta dentro do container em `0.0.0.0`; fora dele, o padrão é `127.0.0.1`.

O Dockerfile usa Java 21 no build e no runtime e usuário sem privilégios no runtime. O build empacota com `-DskipTests`; execute os testes separadamente antes de atualizar.

## Interromper e reiniciar

```powershell
docker compose stop
docker compose start
```

Também é possível executar `docker compose down` e depois `docker compose up -d`: o volume nomeado `postgres_data` é preservado. O nome do projeto Compose é fixo para estabilizar o nome do volume.

**Atenção: remover o volume, inclusive com `docker compose down -v`, pode causar perda definitiva dos dados. Nunca use esse comando para atualizar. Limpezas de volumes e reset do Docker Desktop também podem apagar dados. O volume não substitui backups.**

`restart: unless-stopped` permite reinício após o Docker voltar a funcionar, desde que os containers não tenham sido parados manualmente. Configure o Docker Desktop para iniciar com o Windows se desejar esse comportamento.

## Atualizar sem perder os dados

1. Faça backup e copie-o para fora do computador.
2. Atualize o código preservando `.env` e o volume existente.
3. Execute os testes com JDK 21 e Docker ativo.
4. Execute `docker compose up -d --build`.
5. Confira `docker compose ps` e os logs.

Flyway aplica migrations e Hibernate apenas valida o schema (`ddl-auto=validate`). Migrations já aplicadas não devem ser alteradas. Mudanças de versão principal do PostgreSQL exigem planejamento e migração própria; não substitua a imagem por uma versão principal diferente sobre o mesmo volume.

## Testes e compilação

Com JDK 21:

```powershell
.\mvnw.cmd test
.\mvnw.cmd verify
```

`test` executa JUnit 5 e testes MVC, sem banco pessoal. `verify` também executa `*IT`, iniciando um PostgreSQL descartável com Testcontainers. Docker precisa estar operacional; indisponibilidade deve produzir falha explícita, sem mascarar integração não executada. Mockito valida serviços de domínio sem banco; os testes de integração exercitam PostgreSQL real e isolado.

O JAR fica em `target/controle-financeiro-0.1.0-SNAPSHOT.jar`. Os testes de integração preparados verificam migrations, constraints, JPA, idempotência do Flyway, liquidação, estornos, transferências, recorrências, faturas, contratos, reservas, rendimentos, relatórios, exportações sem escrita, rollback e confirmações concorrentes. Não monta o volume pessoal.

Para executar a aplicação diretamente com Maven, configure `DB_URL`, `DB_USER` e `DB_PASSWORD` para um PostgreSQL de desenvolvimento separado. O `.env` é carregado pelo Compose, não automaticamente pelo Spring Boot. O PostgreSQL do Compose não possui porta publicada por padrão.

## Backup

Com o serviço `db` iniciado:

```powershell
.\scripts\Backup.ps1
# Destino alternativo, por exemplo dispositivo externo:
.\scripts\Backup.ps1 -BackupDirectory 'E:\BackupsFinancas'
```

O script usa `pg_dump --format=custom`, verifica o catálogo com `pg_restore --list`, copia o binário via `docker compose cp` e gera um checksum SHA-256. O nome contém data, hora e identificador único. O destino padrão é `backups/`, no host, **fora do volume PostgreSQL**. Arquivos temporários incompletos terminam em `.partial`.

Copie `.dump` e `.dump.sha256` para dispositivo externo ou armazenamento seguro, preferencialmente criptografado. Os backups contêm dados financeiros e não são criptografados pelo script. Conserve múltiplas versões e faça ensaios de restauração em ambiente descartável. Verificar o catálogo e o checksum não substitui um ensaio completo.

## Restaurar

Faça um backup do estado atual e utilize uma versão da aplicação compatível com o schema salvo. Nunca restaure em paralelo a outra operação de manutenção.

```powershell
.\scripts\Restore.ps1 -BackupFile '.\backups\financas-DATA-HORA-ID.dump'
```

O script verifica o checksum quando disponível e o catálogo antes de pedir que você digite **RESTAURAR**. Só após a confirmação ele para a aplicação e executa `pg_restore --clean --if-exists --single-transaction --exit-on-error`, retomando a aplicação ao terminar. Uma falha de SQL reverte a transação. Restaura os objetos presentes no backup, não remove objetos adicionais ausentes dele; para recuperação entre versões divergentes, use um banco separado e um procedimento de migração revisado.

Não há endpoint de restauração. O script não remove volumes nem bancos. Ferramentas PostgreSQL executam dentro do container, evitando dependência local. Um backup de versão PostgreSQL mais recente pode não ser restaurável em versão antiga.

Se a política local bloquear scripts PowerShell, examine-os e siga a política de execução da sua máquina. Não é necessário desativar essa proteção globalmente.

## Logs e saúde

```powershell
docker compose logs --tail 100 app
docker compose logs --tail 100 db
docker compose logs -f app
Invoke-RestMethod http://localhost:8080/actuator/health
```

Somente o endpoint de saúde é exposto pelo Actuator, sem detalhes internos. Erros inesperados exibem referência de diagnóstico; o handler não registra mensagens de exceção ou conteúdo de formulários. Não habilite logs de parâmetros SQL em produção pessoal.

## Validação manual da infraestrutura

1. Configure `.env` e execute o comando de inicialização.
2. Confirme os dois serviços saudáveis e o endpoint de saúde com `UP`.
3. Abra o dashboard e navegue pelos 12 itens do menu.
4. Reduza a largura da janela: confira o menu móvel, a legibilidade e o acesso por teclado.
5. Abra Configurações e um endereço inexistente para conferir orientação e página de erro.
6. Confira no navegador que CSS, fontes e JavaScript vêm de `localhost`.
7. Gere um backup e verifique `.dump` e `.sha256` fora do volume.
8. Teste persistência apenas com `stop/start` ou `down/up`, sem `-v`.
9. Em uma cópia descartável da instalação, faça um ensaio de restauração; na instalação pessoal, nunca restaure apenas para testar sem proteger os dados atuais.

## Regras financeiras permanentes

- BRL, `BigDecimal`, `NUMERIC(19,2)`, arredondamento `HALF_UP`, `LocalDate` e `America/Fortaleza`.
- Previsto e realizado devem permanecer distintos. Somente movimentações realizadas alteram saldos.
- Transferências e aportes entre contas próprias não são receitas/despesas de consumo.
- Compra de cartão é consumo; pagamento da fatura é caixa, sem duplicar consumo.
- Reservas vinculadas não podem ser somadas novamente ao patrimônio bancário.
- Projeção deve excluir operações já refletidas no saldo atual e considerar o período escolhido.
- Parcelas devem somar exatamente o total; recorrências exigem chave única persistente.
- Operações realizadas exigem estornos consistentes, transações e proteção contra duplicação.
- Total nominal de parcelas restantes não equivale ao saldo devedor oficial.

## Uso do controle financeiro básico

1. Cadastre as contas em **Contas bancárias**, informando o saldo no começo da data de referência.
2. Confira as categorias iniciais. Categorias podem ser editadas ou inativadas; o tipo não pode mudar após seu uso.
3. Cadastre receitas e despesas como previsões. Competência e data de recebimento/vencimento são campos distintos.
4. Confirme o recebimento ou pagamento com o valor efetivo e a data real. Somente essa confirmação movimenta o saldo.
5. Use **Transferir entre contas** para movimentar valores próprios, sem criar receitas/despesas artificiais.
6. Consulte o extrato e registre ajustes com justificativa, se necessário.
7. Se houver erro em uma realização, abra seus detalhes e escolha **Estornar realização**. Depois corrija o lançamento pendente ou cancele-o.
8. Consulte o dashboard por mês e ano, comparando previsto, realizado e saldo projetado.

### Regras aplicadas nesta fase

- O saldo inicial representa o **começo da data de referência**; movimentações nessa data são acrescentadas a ele. Não inclua no saldo inicial valores que também serão registrados como realizados nesse mesmo dia.
- Não são aceitas movimentações realizadas futuras ou anteriores à abertura da conta. Previsões podem ter datas futuras.
- Após qualquer movimentação bancária ou histórico de alocação de reserva, mesmo estornados, saldo inicial e referência ficam bloqueados. Use ajustes para correções posteriores.
- Contas inativas continuam no consolidado, pois a inativação não elimina dinheiro nem histórico. Novas realizações e transferências exigem contas ativas; estornos continuam possíveis em contas inativas.
- O saldo pode ficar negativo. Esta versão não presume limite de cheque especial nem impede registrar uma saída real por insuficiência de saldo.
- A liquidação é integral por lançamento, com valor efetivo possivelmente diferente do previsto. Não há pagamentos parciais.
- Estornos são **correções na data financeira original**, com novo registro oposto e vínculo ao original. Assim, os saldos históricos são recalculados. O banco guarda também o instante de registro da movimentação. Uma devolução efetiva em outra data é um fato diferente de corrigir um registro incorreto.
- Lançamentos com histórico financeiro não são excluídos fisicamente. Estorne e cancele para preservar o histórico. Previsões sem movimentação podem ser excluídas com confirmação.
- Ajustes e transferências não entram no resultado de receitas menos despesas. Transferências têm duas movimentações atômicas e podem ser estornadas nas duas contas.
- Formulários financeiros possuem chave de operação persistente: reenviar a mesma operação não repete seus efeitos. Para uma nova alteração após salvar, reabra o formulário. A proteção CSRF permanece independente dessa chave.
- O dashboard usa competência para comparar receitas/despesas. A projeção usa caixa: saldo atual + receitas pendentes − despesas pendentes com data até o fim do mês selecionado, inclusive atrasadas e meses intermediários. Valores realizados não entram novamente.
- Para meses passados, o indicador final mostra o saldo histórico realizado no último dia do mês. A lista de atrasos mostra as despesas ainda pendentes **hoje**, independentemente do mês consultado.

Consulte o [roteiro manual da Fase 2](docs/validacao-fase-2.md#validação-manual) e o [inventário de arquivos](docs/arquivos-fase-2.md).

## Planejamento e recorrências (Fase 3)

- Consulte **Planejamento mensal** por competência. O fluxo de 12 meses começa no saldo de hoje, inclui atrasos no mês atual e transporta o saldo de cada mês para o seguinte.
- Simule receita e despesa adicionais uma única vez no mês escolhido. O cenário não grava previsões nem movimentações e fica disponível somente na consulta após o envio.
- Cadastre recorrências em intervalos de 1 a 12 meses, com início e término opcional. Previsões são recuperadas no startup e diariamente às 00h05 de Fortaleza, até o mês atual + 11 meses.
- Cada ocorrência tem identidade persistente. Alterar ou cancelar o lançamento individual não permite gerá-lo novamente. Alterações da regra valem somente para ocorrências ainda não geradas; início, tipo e frequência ficam fixos após cadastrar.
- Encerrar a regra preserva as previsões existentes. Cancele individualmente as que não ocorrerão. Conta ou categoria inativa suspende a geração.

## Cartões e financiamentos (Fase 4)

1. Cadastre um cartão com apelido, limite, fechamento e vencimento. Não informe número completo, senha ou código de segurança.
2. Registre a compra, seu total, data, categoria e quantidade de parcelas (até 120). O limite estimado considera todas as parcelas em faturas não quitadas. Compras acima dele são recusadas.
3. Compra no fechamento entra na próxima fatura. O primeiro vencimento posterior ao fechamento é calculado com ajuste de dias inexistentes. Um ajuste da primeira fatura exige justificativa, é limitado ao mês anterior/seguinte ao padrão e não pode preceder a data da compra no fechamento.
4. Cada parcela compõe o consumo na competência de sua fatura. O total das parcelas preserva exatamente a compra, com resíduos de centavos nas primeiras parcelas. O extrato bancário permanece intacto até a quitação.
5. Abra a fatura e confirme a quitação integral pela conta e data efetivas. O débito entra somente no caixa, sem nova despesa de consumo. Faturas pendentes são incluídas nas projeções por vencimento, inclusive atrasadas; quitadas não são somadas de novo.
6. Corrija uma quitação por estorno na data original. Para corrigir uma compra, estorne primeiro as faturas quitadas que a contêm e depois cancele a compra com justificativa. Registros e parcelas são preservados. Uma devolução posterior é outro fato, não uma correção retroativa.
7. Cadastre um financiamento pelo **total nominal das parcelas a acompanhar**, quantidade (até 600), primeiro vencimento, categoria e conta. As parcelas são previsões comuns de despesas, com pagamentos e estornos pelos fluxos existentes. O cadastro não gera entrada fictícia de dinheiro.
8. Consulte o contrato para comparar o total original, pagamentos efetivos e **total nominal das parcelas restantes**. Esse total não equivale ao saldo devedor oficial nem ao valor de antecipação.

O dashboard separa despesas pagas diretamente, consumo contratado no cartão e consumo total. O gráfico e as categorias incluem o cartão por competência. As faturas entram somente no fluxo de caixa. Os [roteiros manuais](docs/validacao-fase-4.md#validação-manual) usam dados sintéticos.

## Reservas financeiras (Fase 5)

1. Crie uma meta em **Reservas financeiras**, escolhendo a conta onde o dinheiro já está, valor-alvo e prazo opcional. A meta começa sem alocação e não aumenta o patrimônio.
2. Use **Alocar saldo livre** para destinar parte do saldo realizado da conta. A operação considera todas as reservas da mesma conta e exige saldo livre suficiente, conta e meta ativas.
3. Use **Liberar valor** para devolver parte da reserva ao saldo livre. Isso não gera receita nem crédito bancário. Registre gastos efetivos separadamente em Despesas.
4. Alocações e liberações são registradas hoje. Correções exigem justificativa e geram registro oposto na data original, sem apagar o histórico nem alterar o extrato bancário.
5. Para identificar um rendimento, primeiro cadastre-o em Receitas, na conta correspondente, e confirme o recebimento. A categoria **Rendimentos** é disponibilizada pela migration V5. Depois use **Vincular rendimento recebido** na reserva. O recebimento integral já está no banco: o vínculo apenas o aloca, sem outra receita ou entrada.
6. Cada recebimento bancário só pode ser identificado como rendimento uma vez, inclusive após estornar o vínculo. Para redestinar esse dinheiro posteriormente, use liberação/alocação comuns. Para corrigir a receita, estorne primeiro o vínculo na reserva; depois o recebimento em Receitas.
7. Inativar uma reserva preserva sua alocação e histórico. Liberações e correções continuam possíveis. A conta vinculada e a abertura bancária ficam protegidas após o primeiro histórico, inclusive depois de estornos.
8. Consulte saldo bancário, parte reservada e saldo livre. **Saldo livre = saldo bancário − alocações**. Reservas não são somadas ao patrimônio. O planejamento mantém a alocação atual constante no horizonte, descontando-a uma única vez dos saldos projetados.

Pagamentos, transferências e ajustes bancários reais continuam registráveis mesmo se reduzirem a cobertura das reservas. O saldo livre da conta pode ficar negativo e deve ser revisado na tela de reservas. O consolidado positivo não garante cobertura em cada conta. As posições históricas consideram o corte da data e as correções retroativas. O progresso da meta pode superar 100%; isso não cria novos valores.

Roteiro completo e resultados reais: [validação da Fase 5](docs/validacao-fase-5.md#validação-manual).

## Relatórios e exportações (Fase 6)

- Selecione de 1 a 24 meses, até o mês atual. O padrão é janeiro até o mês atual. O período anterior tem o mesmo número de meses; o mês atual usa a data de hoje como corte do caixa.
- Compare receitas previstas/recebidas, despesas previstas, despesas diretas realizadas, consumo de cartão e resultado com consumo contratado. Meses sem atividade aparecem na evolução. A variação percentual usa o valor absoluto da base anterior; base zero aparece como **Sem base**.
- **Categoria da competência** filtra os lançamentos e parcelas, incluindo categorias inativas. **Conta do caixa** filtra os saldos e movimentos, incluindo contas inativas. Os filtros são independentes: pagar uma fatura não atribui o consumo do cartão à conta pagadora.
- Consulte a reconciliação: saldo anterior + aberturas de contas no período + receitas recebidas − despesas diretas − quitações de fatura + transferências líquidas + ajustes = saldo realizado no corte. Aberturas não são receitas. Estornos mantêm original e registro oposto na data financeira original.
- A parte reservada já está no saldo bancário. Os saldos mensais e a parte reservada usam o mesmo corte; livre = saldo bancário − reservado. Rendimentos identificados na reserva não entram novamente como receita.
- Baixe CSVs de competência, caixa ou resumo mensal. Usam UTF-8 com BOM, ponto e vírgula, CRLF, dinheiro em BRL com duas casas/decimal vírgula e datas ISO. Os nomes identificam período e filtros pertinentes; o CSV mensal também informa os IDs dos filtros.
- Campos textuais com prefixos de fórmula são tratados como texto; isso altera a representação desses campos para consulta em planilhas. Valores monetários tipados permanecem numéricos. CSV é exportação de consulta, não formato de restauração nem substituto do backup binário.

O relatório é somente leitura e não cria previsões, ajustes, movimentos ou operações. A Fase 6 não exige nova migration: V1–V5 foram preservadas. Veja o [roteiro manual e encerramento](docs/validacao-fase-6.md#encerramento-do-roteiro).

## Limitações atuais

Sem autenticação, integração bancária, importação de faturas ou backups automáticos. O roteiro funcional de seis fases terminou no código; não há nova fase funcional cadastrada. Sem paginação ou busca textual; permanecem os filtros dos lançamentos.

Recorrências são mensais, com intervalo de 1 a 12 meses; não há regras semanais. Simulações são temporárias e limitadas ao horizonte de 12 meses. Editar uma regra não reescreve ocorrências existentes.

Cartões usam quitação integral, sem pagamentos parciais, rotativo, juros automáticos, créditos de lojista, devoluções posteriores ou renegociação de fatura. Fechamento e vencimento ficam protegidos após gerar uma fatura. O limite é uma estimativa local; contas e cartões inativos preservam débitos e histórico.

Financiamentos distribuem um total nominal informado em parcelas mensais. Não calculam SAC, Price, indexadores, taxas, seguros, amortização ou descontos por antecipação. O contrato original fica preservado; ajustes ocorrem nas previsões individuais. Cadastre apenas as parcelas que deseja acompanhar para contratos já existentes.

Reservas são alocações em uma única conta por meta, sem saldo patrimonial independente, cotação de investimentos, cálculo automático de juros ou movimentação bancária automática. Não há alocações futuras/retroativas comuns nem transferência de meta entre contas após histórico. Rendimentos usam recebimentos integrais já realizados; não há rateio de um recebimento entre várias metas como rendimento. O acumulado de rendimentos identifica o histórico, não um valor adicional ao reservado.

Relatórios são mensais e limitados a 24 meses por consulta, com comparação ao intervalo anterior de mesma duração. Carregam o detalhamento do intervalo em memória e não possuem paginação. Os gráficos têm tabelas equivalentes, mas sua execução visual no navegador e a abertura dos CSVs em Excel/LibreOffice permanecem pendentes. Não há exportação PDF/XLSX, relatório fiscal oficial ou publicação externa.

A execução real das migrations V3–V5, os testes PostgreSQL e o ensaio de backup/restauração permanecem pendentes enquanto o Docker Engine não estiver acessível. Os testes HTTP usam fixtures/repositórios mockados e não validam persistência. A aplicação não deve ser publicada externamente.

Histórico da fundação: [validação da Fase 1](docs/validacao-fase-1.md).
