---
name: new-use-case
description: Cria um novo caso de uso ponta a ponta na arquitetura hexagonal do Brazil Bank (Command, porta UseCase, implementação Service, bean de config, endpoint, DTOs, mappers e teste). Use quando o usuário pedir um novo endpoint, ação ou funcionalidade em um módulo existente (ex.: "atualizar cliente", "buscar conta por id", "depositar").
argument-hint: <Acao> <Modulo> (ex.: Update Customer)
---

# Novo caso de uso

Argumentos: `$ARGUMENTS` (ação + módulo). Se faltar informação (campos, regras, verbo HTTP), pergunte antes de gerar.

Pacote raiz: `br.com.anderson17ads.brazilbank` (abreviado como `<root>`). Siga **estritamente** o CLAUDE.md (recursos do Java 25 adotados, regra de dependência, nomenclatura).

## 1. Leia antes de escrever
Abra o caso de uso equivalente mais próximo e copie o estilo:
- `<root>/application/usecase/customer/create/` (com policies + criação da entidade)
- `<root>/application/usecase/customer/findById/` (consulta)
- `<root>/infrastructure/config/customer/CustomerUseCaseConfig.java`
- `<root>/adapters/inbound/controllers/CustomerController.java`

## 2. Arquivos a criar/alterar (nesta ordem — de dentro para fora)

1. **Domínio** (se necessário): novo método na porta `<root>/domain/<modulo>/<Modulo>Repository.java`; comportamento novo vai na entidade (ex.: `account.deposit(amount)`), não no use case.
2. **Command** (somente se houver entrada além de um id): `<root>/application/command/<modulo>/<Acao><Modulo>Command.java` — `record`, **sem Lombok**. Se tiver senha, token, CPF ou e-mail, escreva o `toString()` mascarando esses componentes.
3. **Porta de entrada**: `<root>/application/usecase/<modulo>/<acao>/<Acao><Modulo>UseCase.java` — interface com um único método `execute(...)` (sem modificador `public` redundante).
4. **Implementação**: `<Acao><Modulo>Service.java` no mesmo pacote (sem `@Service`: o bean é registrado no `infrastructure/config`) — dependências `private final` via construtor; ordem do `execute`: validar policies -> criar/alterar domínio -> persistir -> retornar. Nunca retornar `null`. Se gravar mais de um agregado, envolver tudo em `unitOfWork.execute(() -> ...)` (porta `application/port/UnitOfWork`).
5. **Bean**: adicionar `@Bean` em `<root>/infrastructure/config/<modulo>/<Modulo>UseCaseConfig.java` retornando o tipo da **interface**.
6. **DTOs** (se necessário): `<root>/adapters/inbound/dto/<modulo>/` — `record`, com Bean Validation (`jakarta.validation`), `@JsonProperty` em snake_case e `@Schema` nos componentes. O mapper cria a Response pelo construtor do record.
7. **Mapper de entrada**: método `toCommand`/`toResponse` em `Inbound<Modulo>Mapper` (métodos `static`).
8. **Endpoint**: método no controller do módulo, injetando a nova interface pelo construtor. Use `ApiPaths`. Status: POST -> 201 + `Location`; GET -> 200; PUT/PATCH -> 200; DELETE -> 204.
9. **Teste unitário**: `src/test/java/<root>/application/usecase/<modulo>/<acao>/<Acao><Modulo>ServiceTest.java` (use a skill `write-tests` como referência).
10. **README.md**: documentar o endpoint na seção "Example Endpoints" (request + response de exemplo).

## 3. Checklist final
- [ ] Nenhum import de Spring/JPA/Lombok em `domain` ou `application`.
- [ ] Command e DTOs são `record`; os que têm dado sensível escrevem o próprio `toString()`.
- [ ] Bean Validation e JPA com `jakarta.*`, nunca `javax.*`.
- [ ] Dinheiro: `BigDecimal` no DTO/Command, convertido para `Money` no use case (antes do `unitOfWork`); ids em `UUID`.
- [ ] Erro de negócio como subclasse de `DomainException` (não `IllegalStateException` em código novo).
- [ ] `./gradlew build` passa.

Ao terminar, explique ao usuário em poucas linhas **qual princípio** cada peça representa (ex.: "a interface `XxxUseCase` é a porta de entrada — o controller depende da abstração, DIP").
