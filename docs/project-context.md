# Contexto do Projeto — Brazil Bank

## Visão

O **Brazil Bank** simula o back-end de um banco digital. Ele tem três objetivos, nesta ordem:

1. **Aprendizado** — praticar Java 8, Spring Boot, arquitetura hexagonal, SOLID e Clean Code.
2. **Portfólio** — demonstrar, para processos seletivos, capacidade de estruturar um sistema de forma profissional.
3. **Comunidade** — servir de referência para outros devs que estudam arquitetura em Java.

Por isso, cada decisão deve ser **explicável**: se não dá para justificar uma escolha em uma frase, ela provavelmente está complexa demais.

## Domínio atual

### Customer (cliente)
- Campos: `id (UUID)`, `name`, `email`, `document`, `phone`, `birthDate`, `createdAt`, `updatedAt`, `deletedAt`.
- Regras:
  - E-mail é único (`CheckCustomerAlreadyExistsByEmailPolicy`).
- Casos de uso: criar, listar, buscar por id.

### Account (conta)
- Campos: `id (UUID)`, `number`, `balance (BigDecimal)`, `customerId`, `type (AccountType)`, `createdAt`, `updatedAt`, `deletedAt`.
- `AccountType`: `CHECKING` (corrente), `SAVINGS` (poupança), `PAYROLL` (salário).
- Regras:
  - O cliente precisa existir (`CheckCustomerExistsByUuidPolicy`).
  - Máximo de 3 contas por cliente (`MaxAccountsPerCustomerPolicy`).
  - Número da conta gerado pelo `AccountNumberPolicy`.
- Casos de uso: criar, listar.

### Linguagem ubíqua

| Termo | Significado |
|---|---|
| Customer | Pessoa titular de uma ou mais contas |
| Account | Conta bancária com saldo, pertencente a um Customer |
| Balance | Saldo da conta, sempre `BigDecimal` |
| Policy | Regra de negócio isolada e reutilizável |
| Use Case | Uma ação que o sistema oferece (ex.: abrir conta) |
| Command | Dados de entrada de um Use Case |

## Roadmap (sugestão de evolução)

Ordem pensada para aprender um conceito novo a cada etapa:

1. **Base sólida**
   - Testes unitários para policies e use cases existentes.
   - Exceções de domínio específicas (`CustomerNotFoundException`, `CustomerAlreadyExistsException`...) no lugar de `IllegalStateException`.
   - Migrations com **Flyway** (substituir `ddl-auto: update`).
   - Documentação da API com **springdoc-openapi** (versão 1.x, compatível com Boot 2.7).
2. **Operações bancárias**
   - Depósito, saque e transferência (`Transaction` como novo módulo).
   - Value Objects: `Money`, `Email`, `Document (CPF)`, `AccountNumber`.
   - Saldo alterado apenas por métodos do domínio (`account.deposit(amount)`, `account.withdraw(amount)`).
   - Controle de concorrência (lock otimista com `@Version` / pessimista) e `@Transactional` no adapter.
   - Idempotência de transferências (chave de idempotência).
3. **Alto volume de processamento**
   - Extrato paginado (`Pageable`).
   - Processamento assíncrono com mensageria (RabbitMQ ou Kafka) — ex.: transferências e notificações.
   - Processamento em lote com **Spring Batch** (ex.: cálculo de rendimento diário, fechamento de fatura).
   - Cache (Redis) para consultas frequentes.
   - Observabilidade: Actuator, métricas, logs estruturados.
4. **Qualidade e entrega**
   - Testcontainers para testes de integração com PostgreSQL real.
   - CI no GitHub Actions (`./gradlew build`).
   - Dockerfile da aplicação.
   - Segurança com Spring Security + JWT.

## Débitos técnicos conhecidos

Itens identificados na análise do código. Resolver aos poucos, cada um em um commit próprio.

| # | Onde | Problema | Por que importa |
|---|---|---|---|
| 10 | `Account` / `Customer` | Construtores vazios públicos e sem validação de invariantes | Permite criar objetos de domínio inválidos |
| 11 | `AccountNumberPolicy` | Número derivado de substring de UUID | Pode colidir; banco real usa sequência + dígito verificador |
| 12 | `application.yml` | `ddl-auto: update` e `show-sql: true` | Sem versionamento de schema; ok só em dev |
| 14 | `src/test` | Sem testes | Testes são o principal diferencial para portfólio |
| 15 | Nomenclatura | Implementação do use case chamada `UseCaseAdapter` | Em hexagonal "adapter" costuma ser a borda; alternativa comum: `XxxService`/`XxxInteractor`. Decisão: manter o padrão atual por consistência até haver um refactor geral |
| 21 | `JpaAccountEntity.type` | Enum sem `@Enumerated(EnumType.STRING)`: o JPA grava a posição (`0`, `1`, `2`) | Reordenar ou inserir um valor no `AccountType` muda o significado dos dados já gravados. Mudar para `STRING` exige migrar os dados existentes (fazer junto com o Flyway, item 12) |
| 22 | Tabela `accounts` (banco) | Coluna `birth_date` órfã, criada pelo campo removido do `JpaAccountEntity` | `ddl-auto: update` cria colunas mas nunca remove; apagar via migration quando houver Flyway (item 12) |
| 23 | `application-dev.yml` / `.env` | O yml lê `DB_PASS`, mas o `.env` define `DB_PASSWORD`; e o Spring Boot não carrega o `.env` sozinho (só o Docker Compose lê) | A aplicação ignora o `.env` e usa sempre os valores padrão do yml. Padronizar o nome (`DB_PASSWORD`) e carregar o `.env` (ex.: `spring.config.import: optional:file:.env[.properties]`) ou documentar o uso de variáveis na IDE |

## Decisões de arquitetura (ADR resumido)

- **Java 8 + Spring Boot 2.7**: alvo deliberado, comum em empresas com sistemas legados. Não atualizar sem decisão explícita.
- **Beans registrados manualmente em `infrastructure/config`**: mantém `domain` e `application` livres de anotações Spring.
- **Uma interface por caso de uso**: favorece ISP e facilita mock nos testes do controller.
- **Policies como classes separadas**: cada regra é testável isoladamente e reutilizável entre use cases.
- **Factories no domínio**: centralizam a criação e a marcação de `createdAt`.
