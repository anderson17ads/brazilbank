# Etapa 3: Spring Boot 4.2 + Java 25

O destino da migração. Três trocas no mesmo commit, feitas uma de cada vez e com o build verde entre elas:
primeiro o **Gradle 9** (ainda com o Spring Boot 3.5), depois o **Spring Boot 4.2** (ainda em Java 17) e por fim o
**Java 25**. Assim, cada teste vermelho tinha um culpado só.

## O que mudou

| | Antes (Boot 3.5.16) | Depois (Boot 4.2.1) |
|---|---|---|
| Java (toolchain, Gradle e imagem Docker) | 17 | **25** (Temurin 25.0.5; bytecode 69) |
| Gradle | 8.14 | **9.9.4** |
| Spring Framework | 6.2.19 | **7.1.1** |
| Spring Security | 6.5.11 | **7.2.1** |
| Spring Batch | 5.2.6 | **6.1.1** |
| Spring Data JPA / Hibernate | 3.5.13 / 6.6.53 | **4.2.1 / 7.4.18** |
| Spring AMQP | 3.2.12 | **4.2.1** |
| Flyway | 11.7.2 | **12.11.0** |
| Tomcat | 10.1.63 | **11.0.30** |
| Jackson | 2.21.10 (`com.fasterxml`) | **3.1.9** (`tools.jackson`; as anotações continuam em `com.fasterxml`) |
| Micrometer | 1.15.12 | **1.18.1** |
| Logback / logstash-logback-encoder | 1.5.34 / 8.1 | **1.6.8 / 9.0** |
| springdoc-openapi | 2.8.17 | **3.3.0** |
| JUnit / Mockito / Lombok | 5.12.2 / 5.17.0 / 1.18.46 | **6.1.3 / 5.24.0 / 1.18.48** |
| Testcontainers | 1.21.4 | **2.0.5** |
| Imagem Docker | `eclipse-temurin:17-jre-jammy` | **`eclipse-temurin:25-jre-noble`** |
| Migrations | V1 a V31 | **V32**: tabelas do Spring Batch 6 |
| Vulnerabilidades aceitas | 3 | **0** |

## Por quê

- **Java 25**: último LTS, com correções até 2033. O Spring Boot 4.2 roda a partir do 17, mas parar no 17 seria
  repetir esta migração em poucos anos.
- **Spring Boot 4.2**: correções gratuitas até dezembro de 2027, e é a linha onde estão as correções das 3
  vulnerabilidades que sobraram da etapa 2.
- **Gradle 9 antes de tudo**: o Gradle 8.14 não roda em Java 25 (o suporte veio no 9.1). Trocado primeiro, ainda com
  o Spring Boot 3.5: os 560 testes passaram, então os problemas seguintes não eram dele.
- **Imagem `noble` (Ubuntu 24.04) em vez de `jammy` (22.04)**: as duas existem para o Java 25. O suporte do `jammy`
  termina em 2027, junto com o do Spring Boot 4.2; o do `noble`, em 2029.
- **As versões que o Boot escolhe, sem exceção**: todas as substituições `ext['...version']` do `build.gradle`, que
  corrigiam vulnerabilidades do Boot 3.5, foram apagadas. Nenhuma fez falta (ver "Vulnerabilidades"). Também saíram a
  substituição do `commons-compress` (o Testcontainers 2 já traz a versão corrigida) e o `jsr305` (o `@Nullable` do
  Spring 7 é o do JSpecify, que dispensa o truque).

## Como foi feito

1. **Gradle 9.9.4** (`./gradlew wrapper`) e o plugin `foojay-resolver-convention` 1.0.0. Build completo verde.
2. **OpenRewrite**, receita `org.openrewrite.java.spring.boot4.UpgradeSpringBoot_4_0`, pelo mesmo *init script* da
   etapa 2. Mudou 67 arquivos: pacotes do Spring Batch 6 e do Jackson 3, os *starters* novos, nomes de propriedades.
3. **Revisão do que ela fez**, de novo arquivo por arquivo (ver "O que quebrou").
4. **Spring Boot 4.2.1** no `build.gradle` e o resto à mão, até o build ficar verde em Java 17.
5. **Java 25**: `JavaLanguageVersion.of(25)`, `./gradlew updateDaemonJvm --jvm-version=25` (o Gradle também roda em
   25), a imagem Docker e o `java-version` do CI.

## Antes e depois

### Os *starters* viraram módulos

O Spring Boot 4 dividiu a autoconfiguração em módulos, um por tecnologia. Os *starters* antigos continuam existindo
em parte, mas alguns mudaram de sentido:

```groovy
// Antes
implementation 'org.springframework.boot:spring-boot-starter-web'
implementation 'org.springframework.boot:spring-boot-starter-amqp'
implementation 'org.springframework.boot:spring-boot-starter-batch'
implementation 'org.springframework.boot:spring-boot-starter-oauth2-resource-server'
implementation 'org.flywaydb:flyway-core'

// Depois
implementation 'org.springframework.boot:spring-boot-starter-webmvc'
implementation 'org.springframework.boot:spring-boot-starter-rabbitmq'      // o starter-amqp agora é o protocolo AMQP 1.0
implementation 'org.springframework.boot:spring-boot-starter-batch-jdbc'   // o starter-batch guarda o histórico em memória
implementation 'org.springframework.boot:spring-boot-starter-security-oauth2-resource-server'
implementation 'org.springframework.boot:spring-boot-starter-flyway'       // sem ele, o Flyway nem roda
```

Dois desses são armadilhas: com o `starter-amqp`, os pacotes do Spring Rabbit somem (o código nem compila); com o
`starter-batch` sem `-jdbc`, tudo compila e roda, mas o histórico dos jobs fica **em memória**. Depois de reiniciar, a
aplicação não saberia que um dia já foi pago e pagaria de novo.

Nos testes, o mesmo: `spring-boot-starter-webmvc-test` (`@WebMvcTest`), `spring-boot-starter-restclient-test`
(`TestRestTemplate`), `spring-boot-starter-security-test` (ver "O que quebrou") e `spring-boot-micrometer-metrics-test`
(`@AutoConfigureMetrics`, que voltou a ter esse nome).

### Spring Batch 6: `JobOperator` no lugar de `JobLauncher`

```java
// Antes
JobExecution execution = jobLauncher.run(job, parameters);

// Depois: o JobOperator inicia, para e reinicia; o JobLauncher foi marcado como obsoleto
JobExecution execution = jobOperator.start(job, parameters);
```

O `JobExplorer` (leitura do histórico) também ficou obsoleto: o `JobRepository` agora lê e grava, e o
`InterruptedJobRecovery` e o `JobHistory` passaram a recebê-lo. O operador da *thread* própria (o gatilho manual)
é um `TaskExecutorJobOperator`, que exige um `JobRegistry` (usado para achar um job pelo nome). Como ele sempre recebe
o próprio job, um registro vazio (`MapJobRegistry`) basta.

Os pacotes também mudaram (`org.springframework.batch.core.Job` → `core.job.Job`, `JobParameters` →
`core.job.parameters.JobParameters`, `RepeatStatus` → `infrastructure.repeat.RepeatStatus`), e o *step* recebe a
transação por um método próprio:

```java
// Antes
.<UUID, UUID>chunk(chunkSize, transactionManager)
// Depois
.<UUID, UUID>chunk(chunkSize)
.transactionManager(transactionManager)
```

### Jackson 3

Pacote novo (`com.fasterxml.jackson.databind` → `tools.jackson.databind`), mas as anotações (`@JsonProperty`) ficaram
no pacote antigo: nenhum DTO mudou. O que mudou foram as classes que usam o `ObjectMapper`:

| Antes (Jackson 2) | Depois (Jackson 3) |
|---|---|
| `JsonProcessingException` (verificada) | `JacksonException` (não verificada) |
| `jsonNode.asText()` | `jsonNode.asString()` |
| `Jackson2JsonRedisSerializer` | `JacksonJsonRedisSerializer` |
| `Jackson2JsonMessageConverter` | `JacksonJsonMessageConverter` |
| `Jackson2ExecutionContextStringSerializer` | `JacksonExecutionContextStringSerializer` |
| `new ObjectMapper().registerModule(new JavaTimeModule())` | `new JsonMapper()` (as datas do `java.time` já vêm de fábrica) |

## O que quebrou

### O OpenRewrite foi além do pedido (de novo)

Como na etapa 2, a receita inclui as do Java 17 e trocou `!optional.isPresent()` por `isEmpty()`, um `cast` por
`instanceof` com *pattern* e uma concatenação por *text block*: desfeito, as regras do Java 8 valem até a etapa 4.
Ela também:

- reescreveu uma mensagem de erro citada no capítulo da etapa 2 (documento histórico; desfeito);
- acrescentou `jaxb-api` ao `build.gradle` e fixou os *starters* de teste na versão 4.0.11, mais velha que o Boot
  4.2.1 (removido; a versão vem do Boot);
- **trocou `max-attempts: 3` por `max-retries: 3`**, o que parecia só um nome novo. Não era (próxima seção).

### Uma mensagem com erro passou a ser tentada 4 vezes

No Spring Boot 4, `spring.rabbitmq.listener.simple.retry.max-attempts` (tentativas, contando a primeira) foi
substituída por `max-retries` (**novas** tentativas, depois da primeira). A troca automática manteve o número 3, ou
seja, 1 + 3 = 4 tentativas antes da *dead letter queue*.

Nenhum teste percebeu: o teste da DLQ só conferia que a mensagem chegava lá, não quantas vezes ela tinha sido
tentada. Um teste novo (`NotificationRetryIntegrationTest`) observa o caso de uso com um *spy* e conta as chamadas:

```
TooManyActualInvocations: Wanted 3 times: But was 4 times
```

Correção: `max-retries: 2`, com um comentário no `application.yml` explicando a conta. É o tipo de mudança que só
aparece lendo as notas de versão ou com um teste que mede o comportamento, não o resultado.

### `JobRegistry` não existe mais como bean

```
No qualifying bean of type 'org.springframework.batch.core.configuration.JobRegistry' available
```

O Spring Boot 4 não cria mais um `JobRegistry`. Correção: o operador da *thread* própria usa um `MapJobRegistry`
vazio (ver "Antes e depois"). O código compilava; só a aplicação subindo nos testes de integração mostrou.

### As tabelas do Spring Batch mudaram de novo (migration V32)

O script do próprio Spring Batch (`migration/6.0/migration-postgresql.sql`) só renomeia uma sequência
(`BATCH_JOB_SEQ` → `BATCH_JOB_INSTANCE_SEQ`). Mas, como na etapa 2, o formato do texto que vira a chave de cada *run*
mudou, e o script não recalcula as chaves já gravadas:

```
Batch 5:  yieldDate={value=2026-12-10, type=class java.lang.String, identifying=true};
Batch 6:  JobParameter{name='yieldDate', value=2026-12-10, type=class java.lang.String, identifying=true}
```

(No Batch 6, o `JobParameter` virou um `record`, e a chave usa o `toString()` dele, sem separador entre os
parâmetros.)

A V32 renomeia a sequência e recalcula as chaves em SQL. Um parâmetro identificador de outro tipo (data, número
decimal), que o projeto nunca usou, para a migration antes de mudar qualquer coisa. O `MigrationIntegrationTest`
grava um dia pago antes da V32 e confere que a chave é exatamente a que o `DefaultJobKeyGenerator` do Batch 6
calcula. Sem o recálculo, o teste falha (conferido). O teste da V31 passou a comparar com o texto do Batch 5 escrito à
mão, já que o gerador disponível agora é o do 6.

### O contexto antigo continua legível (conferido, não suposto)

Na etapa 2, o histórico antigo deixou de ser lido e só o teste de ponta a ponta mostrou. Desta vez, a dúvida foi
testada antes: o serializador do Jackson 3 lê o JSON que o do Jackson 2 gravou (com o tipo do mapa em `"@class"`)?

O teste de reinício (`SavingsYieldIntegrationTest`) agora grava o contexto **literalmente** como o Batch 5 o deixa,
com o leitor parado depois da 100ª conta, e confere que o reinício continua dali. Ele passa, e falha sem o bean do
serializador JSON (conferido). De ponta a ponta, o mesmo resultado (ver "Ao fim da etapa").

### Nos testes dos controllers, o cliente logado chegava `null`

```
expected: 9864a003-b874-4e12-9e10-845ab60d9f78
 but was: null
```

O `@LoggedInCustomerId` é um `@AuthenticationPrincipal`, que o Spring Security resolve. No Spring Boot 4, o
`@WebMvcTest` só liga o Spring Security nos testes se o módulo de teste dele estiver no *classpath*. Sem ele, o
controller recebia `null` no lugar do id. Correção: `testImplementation 'spring-boot-starter-security-test'`.

### 422 mudou de nome

```
expected: 422 UNPROCESSABLE_ENTITY
 but was: 422 UNPROCESSABLE_CONTENT
```

Mesmo código, nome novo: a RFC 9110 (2022) renomeou o 422 para *Unprocessable Content*, e o Spring 7 seguiu.
`HttpStatus.UNPROCESSABLE_ENTITY` e `status().isUnprocessableEntity()` estão obsoletos; os testes usam os nomes novos.
A API responde exatamente igual.

### `start(any(), any())` ficou ambíguo

O `JobOperator` tem dois `start`: o novo, `start(Job, JobParameters)`, e o antigo, `start(String, Properties)`. Nos
*mocks*, `any()` serve para os dois, e o Java não sabe qual escolher. Correção: `any(Job.class), any(JobParameters.class)`.

### O JDK 25 não instalou na primeira vez

```
Unable to download toolchain matching the requirements ({languageVersion=25, ...})
    ... jdk-25.0.5.1+2 -> C:\Users\...\.gradle\jdks\eclipse_adoptium-25-amd64-windows.2
```

O Gradle baixou o JDK, mas não conseguiu mover a pasta extraída para o lugar final. No Windows, é comum: o antivírus
ainda está lendo os arquivos recém-extraídos. Na segunda tentativa, funcionou. Não é um problema do projeto, mas é o
primeiro erro que alguém vai ver ao clonar e rodar no Windows.

### O Mockito avisou que vai deixar de funcionar

```
WARNING: A Java agent has been loaded dynamically (...byte-buddy-agent-1.18.17.jar)
WARNING: Dynamic loading of agents will be disallowed by default in a future release
```

O Mockito altera classes durante os testes por meio de um agente da JVM, que ele mesmo carregava ao rodar. Desde o
Java 21, a JVM avisa que isso será proibido. Correção, como a documentação do Mockito recomenda: o Gradle passa o
Mockito como agente ao iniciar a JVM dos testes (`-javaagent`, configuração `mockitoAgent` no `build.gradle`). O aviso
sumiu.

### Uma exclusão deixou de excluir (descoberto depois da etapa 4)

O `application.yml` desligava as métricas dos comandos do Redis, por causa de um ciclo na subida no Spring Boot 2.7:

```yaml
spring.autoconfigure.exclude:
  - org.springframework.boot.actuate.autoconfigure.metrics.redis.LettuceMetricsAutoConfiguration
```

No Spring Boot 4, essa classe não existe mais: as métricas do Lettuce vêm da API de *Observation*
(`LettuceObservationAutoConfiguration`, no módulo `spring-boot-data-redis`), com outro nome (`lettuce_seconds`) e
etiquetas no padrão do OpenTelemetry (`db_operation`). O Spring Boot **ignora sem aviso** a exclusão de uma classe
que não existe (ele só reclama de uma classe que existe e não é de autoconfiguração). Resultado: desde esta etapa, as
métricas estavam ligadas, o ciclo não voltou (a aplicação subia normalmente) e a exclusão era uma linha morta, que
ainda documentava um problema inexistente.

Só apareceu ao tratar o débito das métricas do Redis: a primeira coisa foi tirar a exclusão para ver o ciclo, e ele
não veio; com a exclusão de volta, as métricas continuavam lá. Lição: ao migrar, conferir que cada `exclude` ainda
aponta para uma classe que existe. Agora um teste de integração prende o comportamento (as métricas existem), em vez
de um comentário.

### A escrita no cache deixou de esperar o Redis (descoberto depois da etapa 4)

No Spring Data Redis 4, o `put` e o `evict` do cache são enviados sem esperar a resposta do Redis (a opção
`immediateWrites()` do `RedisCacheWriter` volta ao comportamento de esperar). Só a leitura e o `putIfAbsent` esperam.
Apareceu num teste com o Redis congelado: a remoção de uma chave voltou "ok" em 15 ms, enquanto a leitura esperava o
*timeout* de 200 ms e falhava.

O efeito é bom para a API (gravar um cliente nunca espera o Redis), mas mudou duas suposições do código, que foi escrito
como se a escrita esperasse: o `catch` da falha numa escrita quase nunca é acionado (uma escrita com o Redis fora se
perde em silêncio), e o *circuit breaker* contava toda escrita como sucesso. Ao tratar a corrida do cache (débito #56),
a leitura passou a gravar com `putIfAbsent`, que espera a resposta e passa pelo *circuit breaker* de verdade; a
escrita feita ao gravar o cliente continua sem esperar, e os testes esperam que ela chegue ao Redis (Awaitility).

### Mudanças de API nos testes

Nenhum teste foi enfraquecido. Os que mudaram:

| Teste | Mudança | Por quê |
|---|---|---|
| Vários | `com.fasterxml.jackson.databind` → `tools.jackson.databind`; `asText()` → `asString()` | Jackson 3 |
| Testes do Batch | `JobLauncher.run` → `JobOperator.start`; `JobExecution` e `StepExecution` com id, instância e parâmetros no construtor; `createStepExecution` → `new StepExecution` + `addStepExecution` | API do Batch 6 |
| `InterruptedJobRecoveryTest` | Um *mock* de `JobRepository` no lugar de `JobExplorer` + `JobRepository` | O `JobRepository` lê o histórico |
| Controllers | Pacote do `@WebMvcTest`; `isUnprocessableEntity()` → `isUnprocessableContent()` | Módulos do Boot 4; RFC 9110 |
| Integração | Pacote do `TestRestTemplate`; `@AutoConfigureObservability` → `@AutoConfigureMetrics`; `PostgreSQLContainer<?>` → `PostgreSQLContainer` (pacote `org.testcontainers.postgresql`) | Módulos do Boot 4; Testcontainers 2 |
| `AccessTokenIntegrationTest` | `headers.containsKey` → `containsHeader` | `HttpHeaders` deixou de ser um `Map` no Spring 7 |
| `MigrationIntegrationTest` | Chave da V31 comparada com o texto do Batch 5 | O gerador disponível agora é o do Batch 6 |
| `SavingsYieldIntegrationTest` | Contexto gravado literalmente no formato do Batch 5 | Prova o reinício com o JSON do Jackson 2 |

Testes novos: 2 da V32 (chave recalculada; parâmetro de outro tipo para a migration) e o
`NotificationRetryIntegrationTest`.

### O que nada exigiu

- **Hibernate 7**: a validação do schema (`ddl-auto: validate`) e as queries nativas passaram sem mudança.
- **Spring Security 7**: só o pacote do `EndpointRequest` mudou.
- **springdoc 3**: o Swagger e o `ApiDocumentationIntegrationTest` passaram sem mudança.
- **JUnit 6**: nada.
- **Agente do OpenTelemetry 2.34**: no Jaeger, uma transferência continua sendo um *trace* só (52 *spans*), da
  requisição HTTP, passando pelo outbox e pelo RabbitMQ, até gravar a notificação.
- **Propriedades**: o `application.yml` foi conferido contra os metadados do Boot 4.2.1; só a do *retry* mudou.

### O que ficou (débitos)

- **`TestRestTemplate`** está marcado para remoção (o substituto é o `RestTestClient`). As 13 classes de teste que
  o usam continuam funcionando; reescrevê-las junto com o framework misturaria duas mudanças.
- **As linhas fora do JSON ao subir o contêiner** (débito #49) continuam: o aviso do agente do OpenTelemetry, o da JVM
  e o do Logback sobre o *appender* `text`, que também aparece no Logback 1.6.

### Avisos que sumiram

- **Métrica do Spring Batch** (débito #60): o Spring Batch 6 não registra mais `spring.batch.job.active`, a métrica com
  dois conjuntos de *tags* que o Prometheus recusava. O tempo de cada job continua em `spring_batch_job_seconds`, com o
  `status` da execução.
- O aviso do `jsr305` (`unknown enum constant When.MAYBE`), que exigia a dependência no `build.gradle`.

## Vulnerabilidades

Com o Spring Boot 4.2.1 e **nenhuma** versão substituída, o OSV-Scanner não encontra nada nas 240 bibliotecas do
`gradle.lockfile`. O `osv-scanner.toml` ficou vazio, só com as instruções e o formato de uma entrada.

| Ponto | Vulnerabilidades aceitas |
|---|---|
| Spring Boot 2.7 + Java 8 (início) | 49 |
| Spring Boot 3.5 + Java 17 (etapa 2) | 3 |
| Spring Boot 4.2 + Java 25 (etapa 3) | **0** |

## Ao fim da etapa

- `./gradlew build` em Java 25: **563 testes, 0 falhas** (560 da etapa 2, mais 2 da V32 e 1 das tentativas da fila).
  Nenhum aviso de compilação, além dos usos do `TestRestTemplate`.
- Imagem Docker numa rede descartável com PostgreSQL, RabbitMQ e Redis próprios: sobe em Java 25.0.5;
  **`smoke-test.sh` passou nos 12 passos**.
- Atualização de um banco com histórico do Batch 5 (imagem da etapa 2, depois a da etapa 3, no mesmo banco):
  - a imagem da etapa 2 pagou 100 das 250 contas de um dia e falhou (um *trigger* no banco recusou a 151ª);
  - a da etapa 3 aplicou a V32, leu a execução antiga pelo `GET`, reconheceu a limpeza do dia (`COMPLETED`, sem rodar
    de novo) e **continuou o dia que falhou do ponto onde o Batch 5 parou**: leu só as 150 contas restantes, e cada
    conta recebeu exatamente um rendimento;
  - repetir o dia respondeu `COMPLETED`, e um dia novo rodou.
- Monitoramento: todas as métricas usadas pelo painel e pelos alertas continuam com o mesmo nome no
  `/actuator/prometheus`.
- Vulnerabilidades aceitas: **3 → 0**.
