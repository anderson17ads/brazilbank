# Migração: Java 8 + Spring Boot 2.7 → Java 25 + Spring Boot 4.2

Registro da migração do Brazil Bank, etapa por etapa: o que mudou, por quê, o que quebrou e como foi resolvido.
Escrito para quem vai fazer a mesma migração num sistema legado.

**Concluída em dezembro de 2026**: de 49 vulnerabilidades aceitas para nenhuma, com 557 testes no início e 565 no fim.
O balanço e as lições estão no fim do [capítulo da etapa 4](04-fechamento.md#ao-fim-da-migração).

## Por que migrar

O projeto nasceu em Java 8 + Spring Boot 2.7 de propósito: é o que muitas empresas ainda rodam. O custo apareceu
quando o CI passou a procurar vulnerabilidades conhecidas nas bibliotecas (OSV-Scanner, dezembro de 2026):

- Eram cerca de **140 CVEs em 34 bibliotecas**. Subindo cada biblioteca até a última versão que roda em Java 8, sobraram
  **49 sem correção**, aceitas com justificativa no `osv-scanner.toml`.
- As correções existem, mas só nas linhas novas (Spring Framework 6.2+/7, Spring Security 6.5+, Spring Boot 3.5+), que
  exigem **Java 17** no mínimo. O Spring Boot 2.7 não recebe correções gratuitas desde novembro de 2023.
- O Java 8 em si não é o problema: ele ainda recebe correções de segurança. O que prende é o framework, e o framework
  novo exige um Java novo.

Ficar parado significa uma lista de vulnerabilidades aceitas que só cresce. Migrar é o que as empresas com sistemas
legados precisam fazer, e um registro honesto do caminho vale tanto quanto o código.

## Para onde

| | Antes | Depois | Por quê |
|---|---|---|---|
| Java | 8 | **25** | Último LTS (setembro de 2025), suporte até 2033. O 21 também é LTS, mas já está uma versão atrás; o 26 e o 27 não são LTS (6 meses de correções cada) |
| Spring Boot | 2.7.18 | **4.2** | Correções gratuitas até dezembro de 2027. O 3.5 é só caminho: as correções gratuitas dele acabaram em junho de 2026 |
| Gradle | 8.14 | 9.x | O Gradle 9 é o que suporta o Java 25. Não roda com o plugin do Spring Boot 2.7 (ver etapa 1) |

Datas de suporte conferidas em <https://endoflife.date> em 21/12/2026.

## Ponto de partida (commit `4c0a416`)

| | |
|---|---|
| Código | 256 classes de produção, 107 de teste |
| Testes | **557**, 0 falhas (unitários, web e integração com PostgreSQL, RabbitMQ e Redis reais) |
| Vulnerabilidades aceitas | **49** (`osv-scanner.toml`) |
| Migrations Flyway | V1 a V30 |
| Spring Framework / Security / Batch / Data | 5.3.39 / 5.7.14 / 4.3.10 / 2.7.18 |
| Hibernate / Flyway | 5.6.15 / 8.5.13 |
| Jackson / Tomcat | 2.18.13 / 9.0.125 |
| springdoc / Testcontainers / Lombok | 1.8.0 / 1.21.4 / 1.18.30 |
| JUnit / Mockito | 5.8.2 / 4.5.1 |
| Logback / logstash-logback-encoder | 1.2.13 / 7.2 |

O que vai mudar no código, contado antes de começar:

| Assunto | Onde | Tamanho |
|---|---|---|
| `javax.*` → `jakarta.*` | entidades JPA, DTOs, filtros | 40 imports de `javax.persistence`, 19 de `javax.validation`, 9 de `javax.servlet` (os 4 de `javax.crypto` ficam: são do próprio Java) |
| Spring Batch 5 | `BatchConfig`, `CleanupJobConfig`, `SavingsYieldJobConfig`, `JobHistory`, `BatchHistoryCleaner` | Construtores dos jobs e *steps*; nova tabela de parâmetros do histórico (migration nova); datas como `LocalDateTime` |
| Spring Security 6 | `SecurityConfig` | Nova forma de declarar as rotas |
| Hibernate 6 e 7 | 9 queries nativas, entidades | Tipos e *binding* de UUID, validação do schema |
| Jackson 3 | 7 classes de produção usam `ObjectMapper` e afins | Pacote `com.fasterxml.jackson.databind` → `tools.jackson.databind` (as anotações não mudam) |
| Configuração | `application.yml` | Propriedades renomeadas (ex.: `spring.redis` → `spring.data.redis`) |
| Monitoramento | `monitoring/` | Nomes de métricas do Prometheus podem mudar; painel e alertas precisam ser conferidos |

## Etapas

Cada etapa é um commit (ou poucos) com o **build verde** e o seu capítulo neste diretório. Se uma etapa der errado em
produção, ela é desfeita sozinha (`git revert`), sem levar as outras.

| # | Etapa | Capítulo | Estado |
|---|---|---|---|
| 0 | Plano, ponto de partida e decisão registrada | este arquivo | Feito |
| 1 | **Java 17 no Spring Boot 2.7**: troca só a JVM. Se algo quebrar, a culpa é da JVM | [`01-java-17.md`](01-java-17.md) | Feito |
| 2 | **Spring Boot 3.5**: `jakarta.*`, Spring Security 6, Hibernate 6, Spring Batch 5, springdoc 2. O passo grande | [`02-spring-boot-3.md`](02-spring-boot-3.md) | Feito |
| 3 | **Spring Boot 4.2 + Java 25**: Spring Framework 7, Hibernate 7, Jackson 3, Testcontainers 2, JUnit 6, Gradle 9 | [`03-spring-boot-4-java-25.md`](03-spring-boot-4-java-25.md) | Feito |
| 4 | **Fechamento**: `osv-scanner.toml` revisado, regras do `CLAUDE.md` para Java 25, onde (e onde não) usar `record`, painel e alertas conferidos | [`04-fechamento.md`](04-fechamento.md) | Feito |

Por que não pular direto para o 4.2: o guia oficial do Spring recomenda passar pela última 3.x antes. Cada salto tem
quebras próprias, e, com um salto só, um teste vermelho poderia ter vindo de qualquer um dos três.

Por que o Java 17 antes do Spring Boot 3: o Spring Boot 2.7 já roda em Java 17. Trocar a JVM sozinha separa os
problemas da JVM (módulos, reflexão, Lombok, o agente do OpenTelemetry) dos problemas do framework.

## Como cada etapa é verificada

1. `./gradlew build`: os testes atuais passam **sem serem enfraquecidos**. Teste alterado só por mudança de API, e o
   capítulo diz qual e por quê.
2. `docker build` e a aplicação no container (`--profile app`): sobe, *readiness* `UP`, Swagger UI abre.
3. Fluxo de ponta a ponta com o [`smoke-test.sh`](smoke-test.sh): cadastro, login, depósito, transferência,
   notificação chegando pelo RabbitMQ, extrato pelo cursor, um job pelo `/actuator/jobs` e as métricas.
4. Monitoramento: o Prometheus coleta, o painel do Grafana mostra dados e os alertas continuam com teste
   (`promtool test rules`).
5. OSV-Scanner: entradas do `osv-scanner.toml` que deixaram de aparecer são removidas.

## Formato de cada capítulo

- **O que mudou**: versões, antes e depois.
- **Por quê**: a razão de cada mudança, não só "o guia mandou".
- **Antes e depois**: trechos de código das mudanças que ensinam algo.
- **O que quebrou**: o erro como apareceu, a causa e a correção. É a parte mais útil para quem vai migrar.
- **Ao fim da etapa**: testes, vulnerabilidades aceitas, tempo do build.
