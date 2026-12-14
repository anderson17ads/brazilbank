---
name: review-architecture
description: Revisa o código do Brazil Bank (diff atual, arquivo ou pacote) contra as regras da arquitetura hexagonal, SOLID, Clean Code e as restrições do Java 8, com feedback didático. Use quando o usuário pedir revisão, "está certo?", "isso segue a arquitetura?", ou antes de um commit/PR.
argument-hint: [arquivo | pacote | vazio = git diff]
---

# Revisão de arquitetura

Escopo: `$ARGUMENTS`. Se vazio, revise `git diff` + `git diff --staged` (e arquivos novos via `git status`).

## Verificações

### 1. Regra de dependência (bloqueante)
- `domain/**` e `application/**` não podem importar: `org.springframework`, `javax.persistence`, `javax.validation`, `com.fasterxml`, `lombok`, nem pacotes `adapters`/`infrastructure`.
  Comando útil: `grep -rnE "import (org\.springframework|javax\.(persistence|validation)|com\.fasterxml|lombok|br\.com\.anderson17ads\.brazilbank\.(adapters|infrastructure))" src/main/java/br/com/anderson17ads/brazilbank/{domain,application}`
- `application` não importa `adapters`. Controllers não usam repositórios.
- Sem anotações Spring de componente em `domain`/`application`; beans em `infrastructure/config`.
- Entidade JPA não vaza para fora de `adapters/outbound`; domínio não é retornado direto no JSON.

### 2. Java 8 (bloqueante)
Procure: `var `, `record `, `"""`, `List.of(`, `Set.of(`, `Map.of(`, `.toList()`, `.isEmpty()` em `Optional`, `orElseThrow()` sem argumento, `isBlank(`, `strip(`, `repeat(`, `jakarta.`, `switch` com `->`.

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
Para cada item: `arquivo:linha` — problema — **por que** (princípio envolvido, em 1 frase) — sugestão de correção (trecho Java 8 se ajudar).
Não aplique as correções sem o usuário pedir. Itens conhecidos já listados em `docs/project-context.md` ("Débitos técnicos") devem ser apenas referenciados pelo número, não repetidos em detalhe.
