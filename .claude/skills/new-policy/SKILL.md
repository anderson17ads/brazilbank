---
name: new-policy
description: Cria uma regra de negócio isolada (Policy) no domínio do Brazil Bank, com exceção de domínio, bean de configuração, injeção no use case e teste. Use quando o usuário descrever uma regra/validação de negócio (ex.: "cliente precisa ser maior de idade", "saque não pode passar do limite diário").
argument-hint: <descrição da regra>
---

# Nova Policy

Regra: `$ARGUMENTS`.

## Decida primeiro: Policy ou método da entidade?
- **Método da entidade** — se a regra usa apenas o estado do próprio objeto (ex.: saldo insuficiente no `withdraw`). Invariante pertence à entidade.
- **Policy** — se a regra precisa de dados externos (repositório, outra entidade, configuração) ou é compartilhada entre use cases (ex.: `MaxAccountsPerCustomerPolicy`).

Explique a escolha ao usuário em uma frase.

## Passos (caso Policy)
Referências: `domain/account/policy/MaxAccountsPerCustomerPolicy.java`, `infrastructure/config/account/AccountPolicyConfig.java`.

1. `domain/<modulo>/policy/<Descricao>Policy.java`
   - Java puro, dependências `private final` por construtor (apenas portas do domínio).
   - Um método público: `validate(...)` (lança exceção) ou `generate()` (produz valor).
   - Limites como constantes `private static final` (nada de número mágico).
2. Exceção de domínio dedicada estendendo `DomainException`, mensagem em inglês com `String.format`. Não usar `IllegalStateException` em código novo.
3. Registrar `@Bean` em `infrastructure/config/<modulo>/<Modulo>PolicyConfig.java`.
4. Injetar no(s) `<Acao><Modulo>Service` (a implementação do caso de uso) pelo construtor, chamar no início do `execute`, e atualizar o `@Bean` correspondente em `<Modulo>UseCaseConfig`.
5. Teste em `src/test/java/.../domain/<modulo>/policy/<Descricao>PolicyTest.java` cobrindo: caso válido, caso inválido e o **limite** (ex.: exatamente 3 contas).
6. Registrar a regra em `docs/project-context.md` (seção "Domínio atual").

Siga a seção "Recursos do Java 25 no projeto" do `CLAUDE.md`. `./gradlew build` deve passar.
