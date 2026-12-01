# Arquivos da Fase 3

- src/main/java/br/com/descomplicado/financas/planning/: PlanningController, PlanningService, ScenarioForm e package-info.
- src/main/java/br/com/descomplicado/financas/recurrence/: RecurrenceController, RecurrenceForm, RecurrenceRule, RecurrenceRepository, RecurrenceService, RecurrenceRecovery e package-info.
- src/main/resources/db/migration/V3__planejamento_recorrencias.sql.
- src/main/resources/templates/planning/index.html e recurrence/{list,form}.html.
- FinancialEntry, EntryRepository e EntryService: identidade persistente e proteção das ocorrências.
- PageController: rotas funcionais; GlobalExceptionHandler: método HTTP não permitido; fragments/layout.html: identificação da fase.
- Testes: PlanningServiceTest, RecurrenceServiceTest; ajustes em FoundationMvcTest, MvcFixtures, FoundationApplicationTest, FoundationPostgresIT e EntryServiceTest.
- docs/validacao-fase-3.md e este inventário foram concluídos ao iniciar a Fase 4. README e AGENTS receberam o estado consolidado na Fase 4.

V1/V2 foram preservadas. Evidências e prévias em target/, sem dados pessoais.
