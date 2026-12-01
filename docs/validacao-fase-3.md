# Validação da Fase 3

Implementada em 1º de dezembro de 2026; documentação concluída durante o início autorizado da Fase 4. Registra os resultados da execução da Fase 3, sem atribuir aprovação posterior aos testes de banco.

## Entregas e decisões

- Planejamento por competência e fluxo de caixa dos próximos 12 meses. Pendências vencidas no mês atual; saldos transportados incluindo meses intermediários. Meses anteriores usam o saldo histórico.
- Cenário temporário de receita/despesa adicional por mês, sem escrita em banco, com PRG e CSRF.
- Recorrências em intervalos de 1 a 12 meses, com dia de referência e fim opcional. Dias inexistentes ajustados ao fim do mês, preservando o dia de referência.
- Recuperação no startup e diariamente às 00h05 em America/Fortaleza. Horizonte: mês atual + 11; recupera meses anteriores ainda não gerados.
- Migration V3: regra e identidade única por regra/mês em financial_entry. Cancelar ou editar a ocorrência preserva a identidade e impede recriação.
- Edição da regra afeta somente ocorrências ainda não geradas. Início/tipo/frequência ficam fixos; para mudar esses campos, encerre a regra e cadastre outra. Encerrar não cancela previsões existentes.
- OperationGuard e bloqueio pessimista da regra protegem geração concorrente. A ocorrência nunca confirma recebimento ou pagamento automaticamente.

## Resultados reais

| Verificação | Resultado |
| --- | --- |
| Java 21 / testes locais | 89 aprovados; sem falhas, erros ou ignorados |
| JAR executável | Gerado durante verify |
| CSRF, chave obrigatória, PRG e validação | Aprovados em MVC |
| Regras de projeção e recorrência | Aprovadas com mocks e relógio fixo |
| verify / PostgreSQL | Falhou antes de iniciar PostgreSQL: ambiente Docker inválido/inacessível |
| Inspeção visual | Prévia sintética do planejamento inspecionada em desktop; restante interrompido pelo usuário com Escape |
| Banco pessoal / backup / restauração | Não utilizados; ensaios não executados |

Evidências em target/phase3-test.log, target/phase3-verify.log, target/phase3-preview e relatórios Maven. O teste PostgreSQL preparado cobre concorrência e preservação das ocorrências; não chegou a executar. A tentativa de navegador headless também falhou ao iniciar a sessão de depuração.

## Validação manual

Execute com dados fictícios após restabelecer Docker e aprovar verify:

1. Crie conta com R$ 1.000,00 de abertura. Cadastre receita pendente de R$ 200,00 e despesa de R$ 100,00: projeção R$ 1.100,00, saldo realizado R$ 1.000,00.
2. No planejamento, simule R$ 50,00 adicionais de despesa. Saldo com cenário: R$ 1.050,00; nenhum lançamento ou extrato novo.
3. Cadastre uma recorrência mensal de R$ 100,00 no dia 31. Confira fevereiro e o retorno ao dia 31 em março.
4. Reenvie a geração: nenhuma ocorrência duplicada. Cancele uma ocorrência e gere de novo: ela continua cancelada.
5. Altere uma previsão individual; gere novamente e confira que a edição foi preservada.
6. Edite o valor da regra: previsões já geradas ficam intactas; o novo valor vale para as futuras ainda não geradas.
7. Encerre a regra: novas ocorrências param e as existentes permanecem.
8. Reinicie somente a aplicação de teste e confirme a recuperação idempotente. Não remova volumes.
9. Confira teclado, menu móvel e tabelas com rolagem interna. Essa inspeção completa permanece pendente.
