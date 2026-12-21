---
name: review-architecture
description: Revisa o código do Brazil Bank (diff atual, arquivo ou pacote) contra as regras da arquitetura hexagonal, SOLID, Clean Code e os recursos do Java 25 adotados pelo projeto, com feedback didático. Use quando o usuário pedir revisão, "está certo?", "isso segue a arquitetura?", ou antes de um commit/PR.
argument-hint: [arquivo | pacote | vazio = git diff]
---

# Revisão de arquitetura

Escopo: `$ARGUMENTS`. Se vazio, revise `git diff` + `git diff --staged` (e arquivos novos via `git status`).

## Verificações

### 1. Regra de dependência (bloqueante)
- `domain/**` e `application/**` não podem importar: `org.springframework`, `jakarta.persistence`, `jakarta.validation`, `com.fasterxml`, `lombok`, nem pacotes `adapters`/`infrastructure`.
  Comando útil: `grep -rnE "import (org\.springframework|jakarta\.(persistence|validation)|com\.fasterxml|lombok|br\.com\.anderson17ads\.brazilbank\.(adapters|infrastructure))" src/main/java/br/com/anderson17ads/brazilbank/{domain,application}`
- `application` não importa `adapters`. Controllers não usam repositórios.
- Sem anotações Spring de componente em `domain`/`application`; beans em `infrastructure/config`.
- Entidade JPA não vaza para fora de `adapters/outbound`; domínio não é retornado direto no JSON.

### 2. Java 25 (seção "Recursos do Java 25 no projeto" do CLAUDE.md)
- **Bloqueante**: `record` com senha, token, CPF ou e-mail sem `toString()` próprio (o `SensitiveRecordToStringTest` também pega); `record` para entidade do domínio, Value Object ou entidade JPA; `orElseThrow()` sem argumento onde a falta do valor é erro de negócio; `List.of`/`toList()` numa lista que depois é alterada ou que pode ter `null`; `javax.persistence`/`javax.validation` (o certo é `jakarta.*`).
- **Melhoria**: classe só com campos `final` + getters que poderia ser `record`; `!optional.isPresent()` (use `isEmpty()`); *cast* logo depois de `instanceof` (use o *pattern*); SQL ou texto de várias linhas concatenado com `+` (use *text block*); `var` que esconde o tipo; `trim().isEmpty()` (use `isBlank()`).

### 3. SOLID
- SRP: use case com mais de uma responsabilidade? Regra de negócio dentro do controller ou do adapter?
- OCP/DIP: dependência de classe concreta onde deveria ser porta?
- ISP: interfaces "gordas"?

### 4. Clean Code e domínio bancário
- Nomes revelam intenção e seguem a tabela de nomenclatura do CLAUDE.md.
- Campos `private final`, injeção por construtor, sem `@Autowired` em campo.
- `Money` para dinheiro no domínio (`BigDecimal` só nas bordas), `UUID` para ids, `java.time` para datas.
- Sem `null` retornado de use case; sem `IllegalStateException` genérica em código novo (usar `DomainException`).
- Sem números mágicos, código morto, imports não usados, comentários óbvios.
- Novas policies/use cases têm teste.

### 5. Preparação para alto volume (aviso, não bloqueante)
- Listagens sem paginação, N+1 em consultas, operações de saldo sem transação/lock, ausência de índices.

## Formato da resposta
Agrupe por severidade: **🔴 Bloqueante**, **🟡 Melhoria**, **🟢 Bom trabalho** (cite o que está bem feito — é um projeto de aprendizado).
Para cada item: `arquivo:linha` — problema — **por que** (princípio envolvido, em 1 frase) — sugestão de correção (trecho de código se ajudar).
Não aplique as correções sem o usuário pedir. Itens conhecidos já listados em `docs/project-context.md` ("Débitos técnicos") devem ser apenas referenciados pelo número, não repetidos em detalhe.
