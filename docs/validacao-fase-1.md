# Validação da Fase 1

Data: 1º de dezembro de 2026. Diretório inicial vazio; todos os arquivos do projeto foram criados nesta fase. Nenhum volume, banco ou backup pessoal foi alterado.

## Resultados

| Verificação | Resultado |
| --- | --- |
| Java exigido | Temurin 21.0.13.1 preparado localmente em `.tools/`, sem alterar Java do sistema |
| Maven Wrapper | 3.9.11; scripts oficiais only-script 3.3.4 |
| `mvnw.cmd package` | **Sucesso**; 26 testes, zero falhas/erros/ignorados; JAR Spring Boot gerado |
| Inicialização HTTP | Servidor real em porta aleatória: dashboard e saúde aprovados, com persistência desabilitada somente neste teste |
| Templates MVC | Os 12 módulos renderizam em pt-BR; recursos locais disponíveis |
| Segurança inicial | POST sem CSRF rejeitado; POST válido redireciona; CSP presente; erro não expõe mensagem sensível |
| Compose | `docker compose --env-file .env.example config --quiet` aprovado |
| Scripts PowerShell | Parser do Windows PowerShell: zero erros sintáticos |
| Layout | HTML gerado pelos testes Thymeleaf inspecionado no Edge headless em 1440 px e 390 px |
| Responsividade | Desktop: clientWidth/scrollWidth 1425/1425; móvel: 390/390; menu móvel abriu após clique |
| `mvnw.cmd verify` | Tentado: integração falhou antes de iniciar PostgreSQL por indisponibilidade do Docker Engine |
| Build Docker | Tentado: falhou no acesso ao Engine, antes de construir a imagem |
| PostgreSQL / Flyway / Hibernate em execução | **Pendente**, pois depende do Docker operacional |
| Execução real de backup/restauração | **Pendente**; não houve banco disponível para ensaio |

O Engine respondeu HTTP 500 nas consultas de API e `_ping`, nos contextos `default` e `desktop-linux`. Testcontainers informou `Could not find a valid Docker environment`. Docker CLI 26.1.4 e Compose 2.27.1 estão instalados; processos do Docker Desktop estavam ativos, mas isso não comprova disponibilidade do Engine. Não foram executados reset do Docker Desktop, remoção de volumes ou outras ações destrutivas.

## Decisões

- Spring Boot **3.5.16** substituiu a proposta 4.2.0 para preservar **JUnit 5**. A tentativa com 4.2 demonstrou incompatibilidade da extensão Spring com JUnit 5 (`NoSuchMethodError`); a linha 3.5 utiliza Spring Framework 6.2.
- Módulos futuros têm páginas informativas, sem cálculos ou valores de demonstração. Chart.js está local, mas ainda não produz gráficos.
- A migration V1 contém apenas um registro técnico, mapeado por JPA. Modelagem financeira será implementada nas fases correspondentes.
- Não há formulários financeiros nesta fase. A proteção CSRF e o redirecionamento são exercitados por um endpoint exclusivo dos testes.
- A execução HTTP de teste sem banco valida a aplicação web e suas propriedades; não substitui o teste de integração PostgreSQL.
- Backups usam formato custom e cópia binária, com verificação de catálogo e checksum. A restauração exige confirmação e usa transação única. Ainda precisam de ensaio real.

## Evidências locais

Gerados em `target/` (ignorados pelo Git):

- `phase1-package.log`: empacotamento aprovado e 26 testes.
- `phase1-verify.log`: tentativa completa, incluindo falha de infraestrutura no Testcontainers.
- `surefire-reports/` e `failsafe-reports/`: relatórios Maven.
- `desktop.png`, `mobile.png`, `visual-check.json`: capturas e medidas do dashboard.
- `preview/`: páginas Thymeleaf renderizadas para inspeção.
- `controle-financeiro-0.1.0-SNAPSHOT.jar`: executável.

O JDK de validação e o script de inspeção do Edge estão em `.tools/`, ignorado pelo Git. A aplicação não depende deles para rodar no Docker.

## Próxima validação operacional

1. Restabeleça o Docker Engine e confirme `docker info`.
2. Com JDK 21, execute `.\mvnw.cmd verify`.
3. Copie `.env.example` para `.env` e defina a senha local.
4. Execute `docker compose up -d --build`.
5. Siga a validação manual do README e faça backup.
6. Ensaie restauração em instalação descartável, somente com confirmação explícita.

A Fase 2 não foi iniciada.
