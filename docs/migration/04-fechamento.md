# Etapa 4: fechamento

As etapas 1 a 3 trocaram a JVM e o framework, mas o código continuou escrito como em Java 8, por convenção: misturar
estilos no meio da migração dificultaria a revisão. Esta etapa decide o que o projeto passa a usar do Java 25, aplica
isso ao código que existe e confere o que sobrou da migração.

## O que mudou

| | Antes | Depois |
|---|---|---|
| Classes só com dados (Commands, DTOs, mensagens...) | classe com campos `final`, construtor e getters, ou Lombok `@Data` | **38 `record`** |
| Lombok | DTOs, cache, mensagens e entidades JPA | **só nas entidades JPA** |
| SQL em várias linhas | `"..." + "..."` | *text block* (`"""`) |
| Regras da linguagem (`CLAUDE.md`) | "Restrições do Java 8" | **"Recursos do Java 25 no projeto"** |
| *Skills* (`.claude/skills/`) | ensinavam Java 8 e, algumas, `javax.*` | Java 25 e `jakarta.*` |
| Código de produção | | **282 linhas a menos** (+688 −970) |
| Testes | 563 | **565** |
| Vulnerabilidades aceitas | 0 | 0 |

## Por quê

- **Uma regra por vez, e nunca as duas**: até aqui, o compilador aceitava o Java 25, e as regras proibiam. Deixar o
  código antigo como está e só escrever o novo em Java 25 daria um projeto com dois estilos para sempre. Por isso, o
  que foi adotado foi aplicado a todo o código, no mesmo commit.
- **Só o que deixa o código mais claro**: cada recurso adotado tem um motivo no `CLAUDE.md`; os que não têm uso hoje
  (*switch* com *pattern*, `sealed`, *virtual threads*) ficaram de fora, até aparecer um caso que peça.

## Records: onde sim

Um `record` é uma classe que só guarda valores: o compilador escreve o construtor, os acessos, `equals`, `hashCode` e
`toString`. É o que os Commands já eram, com 30 linhas a mais cada:

```java
// Antes
public class CreateTransferCommand {
    private final UUID customerId;
    private final UUID sourceAccountId;
    // ... mais 3 campos, o construtor que atribui cada um e 5 getters

    public UUID getSourceAccountId() {
        return sourceAccountId;
    }
}

// Depois
public record CreateTransferCommand(
        UUID customerId,
        UUID sourceAccountId,
        UUID targetAccountId,
        BigDecimal amount,
        UUID idempotencyKey
) {
}
```

Viraram `record`: os 15 Commands que só guardam valores, os 16 DTOs, as 2 mensagens do RabbitMQ, o valor do cache
(`CachedCustomer`), `AccessToken`, `OutboxMessage`, `ErrorResponse` e `ValidationError`. Nos DTOs, as anotações vão
nos componentes, e o Jackson, o Bean Validation e o springdoc as leem do mesmo jeito:

```java
public record TransferRequest(
        @NotNull(message = "Source account id cannot be null")
        @JsonProperty("source_account_id")
        UUID sourceAccountId,
        ...
```

O acesso muda de nome: `command.getAccountId()` virou `command.accountId()`. Foram cerca de 260 chamadas, trocadas a partir
dos erros do compilador, que diz a linha, a coluna e o tipo de cada chamada que deixou de existir. Assim, só mudaram as
chamadas feitas sobre os tipos que viraram `record`. Os mappers, que preenchiam os DTOs com *setters*, passaram a
chamar o construtor.

## Records: onde não

Esta é a parte que ensina mais. Ficaram como classe:

| O quê | Por quê |
|---|---|
| Entidades do domínio (`Account`, `Transfer`...) | Têm identidade, comportamento (`account.deposit(...)`) e dois construtores, um que valida e outro que reconstrói |
| Value Objects (`Money`, `Email`, `Document`...) | O construtor é privado e a criação tem nome (`Money.of`, `AccountNumber.fromSequence`). O construtor de um `record` é sempre público |
| Entidades JPA | O Hibernate precisa de construtor vazio e de campos alteráveis |
| `TransferCompletedEvent` | Só nasce de uma transferência (`TransferCompletedEvent.of(transfer)`, construtor privado). Como `record`, qualquer um montaria um evento com dados inventados |
| `ListTransactionCommand`, `ListNotificationCommand` | Guardam o cursor, que pode ser `null`, mas entregam `Optional<PageCursor>`. O acesso de um `record` devolve sempre o tipo do componente |

### O `toString()` que imprimiria a senha

O `toString()` gerado pelo `record` mostra **todos** os componentes:

```
LoginCommand[email=maria@example.com, password=minha-senha-123]
```

Antes, os Commands não tinham `toString()` (saía `LoginCommand@1b6d3586`, inofensivo), e os DTOs usavam o
`@ToString.Exclude` do Lombok. Sem cuidado, a troca por `record` faria qualquer log que imprimisse um desses objetos
gravar a senha.

Os 10 records com senha, token, CPF ou e-mail escrevem o próprio `toString()`:

```java
@Override
public String toString() {
    return "LoginCommand[email=***, password=***]";
}
```

E um teste novo, o `SensitiveRecordToStringTest`, procura **sozinho** todos os records da aplicação, preenche cada
componente de texto com um valor conhecido e falha se uma senha, token, CPF ou e-mail aparecer no `toString()`. Um
record criado amanhã é conferido sem ninguém lembrar de acrescentá-lo. Ao tirar o `toString()` do `AccessToken`, o
teste falha (conferido).

### O contrato da API não mudou

Trocar todos os DTOs é trocar o que a API recebe e devolve. Para provar que nada mudou, o documento OpenAPI
(`/v3/api-docs`) foi gerado antes e depois e comparado campo a campo: **idêntico**, fora a porta aleatória do teste.
Mesmos nomes em snake_case, mesmos tipos, exemplos e campos obrigatórios. O valor gravado no Redis também mantém os
mesmos nomes; e, se uma cópia antiga não fosse lida, o cache a trataria como ausente e iria ao banco.

## Os outros recursos

| Antes (Java 8) | Depois | Onde | Cuidado |
|---|---|---|---|
| `!optional.isPresent()` | `optional.isEmpty()` | 3 | |
| `if (!(o instanceof Money)) ...; ((Money) o).amount` | `if (!(o instanceof Money that)) ...; that.amount` | 7 | |
| `.collect(Collectors.toList())` | `.toList()` | 9 | A lista é imutável: conferido que nenhuma é alterada depois |
| `Collections.unmodifiableList(new ArrayList<>(c))` | `List.copyOf(c)` | 2 | Não aceita `null` dentro |
| `Arrays.asList(...)`, `Collections.singletonList(...)` | `List.of(...)` | testes | Um teste ficou com `Arrays.asList`: a lista tem `null` (o leitor do job devolve `null` no fim) |
| `value.trim().isEmpty()` | `value.isBlank()` | 5 | O `isBlank` também considera os espaços Unicode (ex.: o espaço ideográfico), que o `trim` não tira: um nome feito só desses espaços passa a ser recusado |
| SQL com `+` | *text block* | 12 queries | O SQL ganha quebras de linha, que o banco trata como espaço |

O texto de apresentação do Swagger, em Markdown, também virou *text block*. A barra no fim da linha (`\`) junta a linha
à seguinte. Para não mudar o que a API mostra, o texto antigo e o novo foram comparados num programa à parte: são a
mesma `String`.

Uma query ficou concatenada de propósito: a de contas que rendem (`JpaAccountRepository`) junta uma constante
(`SAVINGS`) ao texto da anotação, e *text block* não interpola valores.

## O que ficou de fora

- **`var`**: o código atual não ganhou nenhum. A regra permite só quando o tipo está escrito na mesma linha; nos
  outros casos, o tipo explícito ajuda quem lê no GitHub, sem IDE.
- **`TestRestTemplate`** (débito #61): continua nos testes de integração. Trocá-lo pelo `RestTestClient` é reescrever
  13 classes de teste, sem relação com a linguagem; fica para um commit próprio. (Resolvido depois da migração.)
- **As linhas fora do JSON ao subir o contêiner** (débito #49) continuam. (Resolvido depois da migração.)

## Monitoramento

Com a aplicação em Java 25 + Spring Boot 4.2 num contêiner, um Prometheus com a configuração do projeto
(`monitoring/prometheus`) e o tráfego do `smoke-test.sh`:

- os alvos da API (porta de gestão) e do RabbitMQ estão `up`;
- **todas as 17 consultas do painel do Grafana devolvem dados**;
- **os 7 alertas foram carregados**, sem erro de avaliação, e estão inativos, como deveriam;
- `brazilbank_savings_yield_behind_days` fica vazio num banco novo até o primeiro pagamento, como a descrição da
  métrica diz.

Os testes dos alertas (`promtool test rules`) continuam rodando no CI.

## Ao fim da etapa

- `./gradlew build`: **565 testes, 0 falhas** (563 da etapa 3, mais os 2 do `SensitiveRecordToStringTest`).
- Documento OpenAPI idêntico ao da etapa 3.
- Vulnerabilidades aceitas: **0**.

## Ao fim da migração

| | Início (Java 8 + Boot 2.7) | Fim (Java 25 + Boot 4.2) |
|---|---|---|
| Vulnerabilidades aceitas | 49 | **0** |
| Testes | 557 | **565** |
| Suporte gratuito | Spring Boot 2.7 sem correções desde novembro de 2023 | Spring Boot 4.2 até dezembro de 2027; Java 25 até 2033 |
| Migrations do Spring Batch | | V31 (Batch 5) e V32 (Batch 6), com as chaves do histórico recalculadas |

O que mais ensinou, para quem for fazer a mesma migração:

1. **Etapas pequenas, cada uma verde.** Quando um teste ficava vermelho, havia um culpado só.
2. **Testes de integração começam de um banco vazio; a migração de verdade, não.** Os dois problemas mais sérios (o
   histórico do Spring Batch ilegível na etapa 2 e as chaves dos *runs* que mudaram de formato nas etapas 2 e 3) só
   aparecem com dados gravados pela versão anterior. Rodar a imagem antiga e depois a nova sobre o mesmo banco virou
   parte da verificação de cada etapa.
3. **Ferramenta automática é ponto de partida.** O OpenRewrite fez em minutos o trabalho mecânico, mas também trocou
   `max-attempts: 3` por `max-retries: 3`, que mudava o número de tentativas sem nenhum teste perceber.
4. **Teste que mede o comportamento, não só o resultado.** "A mensagem chegou à DLQ" passava com 3 ou com 4
   tentativas; só contar as tentativas mostrou a diferença.
