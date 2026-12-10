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
| 1 | `domain/exception/ErrorMapper` | Importa `org.springframework.http.HttpStatus` | Domínio dependendo de framework quebra a regra de dependência da hexagonal |
| 2 | `domain/exception/ErrorResponse`, `ErrorMapper` | Formato de resposta HTTP dentro do domínio | São detalhes de apresentação; pertencem a `adapters/inbound` ou `infrastructure/exception` |
| 3 | `DomainException(status)` | Exceção de domínio carrega status HTTP | O domínio não deveria conhecer HTTP; o handler mapeia exceção -> status |
| 4 | Policies | Lançam `IllegalStateException` genérica | Sem semântica: tudo vira 400, inclusive "não encontrado" (deveria ser 404) |
| 5 | `FindByIdCustomerUseCaseAdapter` | Retorna `null` e campo não é `private final` | Risco de `NullPointerException`; deveria lançar `CustomerNotFoundException` |
| 6 | `adapters/inbound/mapper/AccountMapper` e `adapters/outbound/mapper/AccountMapper` | Duas classes com o mesmo nome | Confunde imports; padronizar como `InboundAccountMapper` / `OutboundAccountMapper` |
| 7 | `OutboundCustomerMapper.toEntity` | Retorna o objeto de domínio, mas se chama `toEntity` | Nome deveria ser `toDomain` |
| 8 | `AccountResponse` | Campo `customerId` em camelCase no JSON | Resto da API usa snake_case (`customer_id`) |
| 9 | `CustomerIdRequest` | Converte UUID e lança `IllegalStateException` | Pode usar `@PathVariable UUID id` direto e tratar `MethodArgumentTypeMismatchException` |
| 10 | `Account` / `Customer` | Construtores vazios públicos e sem validação de invariantes | Permite criar objetos de domínio inválidos |
| 11 | `AccountNumberPolicy` | Número derivado de substring de UUID | Pode colidir; banco real usa sequência + dígito verificador |
| 12 | `application.yml` | `ddl-auto: update` e `show-sql: true` | Sem versionamento de schema; ok só em dev |
| 13 | `.env` | Arquivo versionado no git | Projeto público: segredos não devem ir para o repositório. Versionar `.env.example` |
| 14 | `src/test` | Sem testes | Testes são o principal diferencial para portfólio |
| 15 | Nomenclatura | Implementação do use case chamada `UseCaseAdapter` | Em hexagonal "adapter" costuma ser a borda; alternativa comum: `XxxService`/`XxxInteractor`. Decisão: manter o padrão atual por consistência até haver um refactor geral |

## Decisões de arquitetura (ADR resumido)

- **Java 8 + Spring Boot 2.7**: alvo deliberado, comum em empresas com sistemas legados. Não atualizar sem decisão explícita.
- **Beans registrados manualmente em `infrastructure/config`**: mantém `domain` e `application` livres de anotações Spring.
- **Uma interface por caso de uso**: favorece ISP e facilita mock nos testes do controller.
- **Policies como classes separadas**: cada regra é testável isoladamente e reutilizável entre use cases.
- **Factories no domínio**: centralizam a criação e a marcação de `createdAt`.
