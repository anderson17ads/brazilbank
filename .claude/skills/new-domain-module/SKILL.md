---
name: new-domain-module
description: Cria um novo módulo/agregado de domínio no Brazil Bank com todas as camadas hexagonais (entidade, porta Repository, entidade JPA, Spring Data repository, adapter, mappers, configs). Use quando o usuário quiser introduzir um novo conceito de negócio, como Transaction, Card, Loan, Statement.
argument-hint: <NomeDoModulo> (ex.: Transaction)
---

# Novo módulo de domínio

Módulo: `$ARGUMENTS`. Antes de gerar, confirme com o usuário: **campos, tipos, relacionamentos e regras de negócio iniciais**. Sugira Value Objects quando fizer sentido (ex.: `Money`), mas não os crie sem confirmação.

Use `customer` como modelo de referência — leia os arquivos antes de escrever.
Pacote raiz `<root>` = `br.com.anderson17ads.brazilbank`; `<m>` = módulo em minúsculo; `<M>` = PascalCase.

## Estrutura a criar

### Domínio (Java puro — zero imports de framework)
- `<root>/domain/<m>/<M>.java` — entidade com campos `private`, `id UUID`, `createdAt/updatedAt/deletedAt LocalDateTime`. Dois construtores: o de **criação** valida as invariantes e marca `createdAt` (ver `Account`/`Transfer`); o de **reconstrução** só atribui (usado pelo mapper de persistência). Comportamentos de negócio são **métodos da entidade** que protegem invariantes e atualizam as datas (ex.: `withdraw` lança exceção se saldo insuficiente e marca `updatedAt`). Sem setters públicos nem `create()/update()/delete()` soltos.
- `<root>/domain/<m>/<M>Factory.java` — **só se** a criação tiver lógica ou colaboradores (ex.: `TransactionFactory` monta a transação a partir do saldo atual da conta). Se ela só faria `new`, não crie.
- `<root>/domain/<m>/<M>Repository.java` — interface (porta de saída) só com os métodos que os use cases precisam.
- Enums em `<root>/domain/<m>/`, policies em `<root>/domain/<m>/policy/`.
- Exceções em `<root>/domain/exception/` (ou `<root>/domain/<m>/exception/`) estendendo `DomainException`.

### Persistência (`adapters/outbound`)
- `entities/Jpa<M>Entity.java` — `@Entity @Table(name = "<m>s")`, Lombok `@Getter @Setter @NoArgsConstructor`, `jakarta.persistence.*`, construtor a partir do domínio. `BigDecimal` com `@Column(precision = 19, scale = 2)` (no domínio o mesmo campo é `Money`; o mapper converte com `Money.of(...)` / `getAmount()`).
- `repositories/<m>/Jpa<M>Repository.java` — `extends JpaRepository<Jpa<M>Entity, UUID>`.
- `repositories/<m>/Jpa<M>RepositoryAdapter.java` — `implements <M>Repository`, converte via mapper. Use o valor retornado por `save(...)`.
- `mapper/Outbound<M>Mapper.java` — `toDomain(Jpa<M>Entity)` e `toJpaEntity(<M>)` (static).

### Configuração (`infrastructure/config/<m>/`)
- `<M>RepositoryConfig`, `<M>PolicyConfig` (se houver policies), `<M>FactoryConfig` (se houver factory), `<M>UseCaseConfig` — `@Configuration` + `@Bean` retornando tipos do domínio/interfaces.

### Entrada (`adapters/inbound`)
- Adicionar constante em `paths/ApiPaths.java`.
- `controllers/<M>Controller.java`, `dto/<m>/<M>Request|Response.java`, `mapper/Inbound<M>Mapper.java`.

### Casos de uso
Para cada ação inicial (normalmente create + list + findById), siga a skill `new-use-case`.

## Considerações de alto volume (o projeto vai processar muito)
- Operações que alteram mais de um agregado (ex.: saldo + transação): envolver o use case na porta `UnitOfWork` (`application/port`), nunca `@Transactional` no domínio/application. Ver `DepositAccountUseCaseAdapter`.
- Entidades alteradas concorrentemente (ex.: saldo): carregar com lock pessimista (`@Lock(PESSIMISTIC_WRITE)` no Spring Data, exposto na porta como `findByIdWithLock`) dentro do `UnitOfWork`; se travar mais de uma linha, sempre na mesma ordem. Manter também `@Version` na entidade JPA + campo `version` no domínio (carregado na reconstrução e devolvido ao salvar). O conflito vira 409 no `GlobalExceptionHandler`.
- Listagens: paginar desde o início. A porta do domínio recebe `page`/`size` e devolve `domain/shared/PageResult`; o `Pageable` fica no adapter; o controller valida `page`/`size` com `@Min`/`@Max` (`PageDefaults`) e devolve `PageResponse` via `InboundPageMapper`. Ver o extrato (`GET /accounts/{id}/transactions`).
- Índices nas colunas usadas em busca (`@Table(indexes = ...)`).

## Final
- Testes unitários de entidade, policies, factory (se houver) e use cases.
- Atualizar `docs/project-context.md` (seção "Domínio atual" e linguagem ubíqua) e `README.md`.
- `./gradlew build` deve passar.
