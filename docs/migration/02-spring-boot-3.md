# Etapa 2: Spring Boot 3.5

O passo grande: o framework inteiro muda de geração. A JVM continua a mesma da etapa 1 (Java 17), então tudo o que
quebrou aqui veio do Spring Boot 3 e das bibliotecas que vêm com ele.

## O que mudou

| | Antes (Boot 2.7.18) | Depois (Boot 3.5.16) |
|---|---|---|
| Spring Framework | 5.3.39 | **6.2.19** |
| Spring Security | 5.7.14 | **6.5.11** |
| Spring Batch | 4.3.10 | **5.2.6** |
| Spring Data JPA / Hibernate | 2.7.18 / 5.6.15 | **3.5.13 / 6.6.53** |
| Flyway | 8.5.13 | **11.7.2** (+ módulo `flyway-database-postgresql`) |
| Tomcat | 9.0.125 | **10.1.63** |
| Jackson | 2.18.13 | **2.21.10** (ainda `com.fasterxml`; o Jackson 3 vem na etapa 3) |
| Micrometer | 1.9 | **1.15.12** |
| Logback / logstash-logback-encoder | 1.2.13 / 7.2 | **1.5.34 / 8.1** |
| springdoc-openapi | 1.8.0 | **2.8.17** (`springdoc-openapi-starter-webmvc-ui`) |
| JUnit / Mockito / Lombok | 5.8.2 / 4.5.1 / 1.18.30 | **5.12.2 / 5.17.0 / 1.18.46** |
| Testcontainers | 1.21.4 | 1.21.4 (agora escolhido pelo Spring Boot) |
| Pacotes de Java EE | `javax.persistence`, `javax.validation`, `javax.servlet` | **`jakarta.*`** |
| Migrations | V1 a V30 | **V31**: tabelas do Spring Batch 5 |
| Vulnerabilidades aceitas | 49 | **3** |

## Por quê

- **Spring Boot 3.5, e não direto o 4.2**: o guia oficial recomenda passar pela última 3.x. Cada geração tem quebras
  próprias; separadas, cada teste vermelho tem um culpado só. O 3.5 é só caminho: as correções gratuitas dele
  acabaram em junho de 2026.
- **`javax.*` → `jakarta.*`**: o Java EE passou para a Eclipse Foundation, que não podia usar a marca "Java" no nome
  dos pacotes. Mesmas anotações, outro pacote. O Spring 6 só aceita o novo.
- **As versões que o Boot escolhe, quase sem exceção**: as substituições do `build.gradle` (`ext['...version']`), que
  seguravam o Boot 2.7, foram todas apagadas e recomeçadas do zero (ver "Vulnerabilidades").

## Como foi feito

1. **OpenRewrite**, a ferramenta de refatoração automática do ecossistema Spring, com a receita
   `org.openrewrite.java.spring.boot3.UpgradeSpringBoot_3_5`, aplicada por um *init script* do Gradle, sem entrar no
   `build.gradle`. Ela trocou os 68 imports `javax` → `jakarta`, os nomes das propriedades e as APIs que só mudaram de
   nome, em 41 arquivos.
2. **Revisão do que ela fez**, arquivo por arquivo (ver "O que quebrou"). Ferramenta automática é ponto de partida,
   não resultado.
3. **O resto à mão**: Spring Batch 5, segurança, erros e testes, até o build ficar verde.

Para quem for repetir: o plugin `org.openrewrite.rewrite` 7.41 e o `rewrite-recipe-bom` 3.38 dependiam de uma versão
de BOM que não estava publicada no Maven Central em dezembro de 2026. As versões 7.39.0 e 3.37.0 funcionaram.

## Antes e depois

### Spring Batch 5: o Spring Boot volta a montar o Spring Batch

```java
// Antes: @EnableBatchProcessing montava tudo, e as fábricas criavam jobs e steps
@Configuration
@EnableBatchProcessing
public class BatchConfig { ... }

return jobs.get(CleanupJobLauncher.NAME).start(purgeOutboxStep)...
return steps.get(name).tasklet(new PurgeTasklet(purgeBatch, batchSize)).build();

// Depois: sem a anotação (no Boot 3 ela DESLIGA a configuração do Boot e as propriedades spring.batch.*);
// o repositório e a transação são passados explicitamente
@Configuration
public class BatchConfig { ... }

return new JobBuilder(CleanupJobLauncher.NAME, jobRepository).start(purgeOutboxStep)...
return new StepBuilder(name, jobRepository).tasklet(new PurgeTasklet(purgeBatch, batchSize), transactionManager).build();
```

Outras mudanças da API: `SimpleJobLauncher` → `TaskExecutorJobLauncher`; o escritor recebe `Chunk<? extends UUID>`,
não `List`; as datas do histórico são `LocalDateTime`, não `java.util.Date` (o `InboundJobMapper` ficou mais simples:
não converte mais fuso).

### Spring Security 6: a página de erro também passa pela segurança

```java
.requestMatchers(EndpointRequest.toAnyEndpoint()).permitAll()
// O encaminhamento interno para a página de erro (ex.: depois de recusar "/accounts;x=1") passa pelas regras
// desde o Spring Security 6. Sem esta linha, o 400 virava 401. Pedir /error direto continua exigindo token.
.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
.anyRequest().authenticated())
```

`antMatchers` virou `requestMatchers` (feito pelo OpenRewrite).

### Rota inexistente: de página do Boot para exceção

Desde o Spring Framework 6.1, uma rota que ninguém atende lança `NoResourceFoundException`. O `GlobalExceptionHandler`
tem um tratamento genérico para `Exception`, que respondia **500**. Um tratamento próprio devolve o 404 no formato de
erro da API:

```java
@ExceptionHandler({NoHandlerFoundException.class, NoResourceFoundException.class})
public ResponseEntity<ErrorResponse> handleNoHandlerFoundException(HttpServletRequest request) { ... }
```

## O que quebrou

### O OpenRewrite foi além do pedido

A receita do Boot 3.5 inclui as do Java 17. Ela trocou `!optional.isPresent()` por `optional.isEmpty()`, um `cast`
por `instanceof` com *pattern* e uma concatenação por *text block*. Tudo foi desfeito: até a etapa 4, as regras do
Java 8 do `CLAUDE.md` continuam valendo por convenção. Ela também:

- acrescentou `jaxb-api`, `jakarta.batch-api` e `jakarta.servlet-api` ao `build.gradle`, que a aplicação não usa
  (removidos);
- reformatou os construtores dos jobs com a vírgula no começo da linha (`    , JobRepository jobRepository`)
  (reescritos: `CleanupJobConfig` recebe o repositório e a transação no construtor);
- trocou `@Query(nativeQuery = true)` por `@NativeQuery`, a anotação nova do Spring Data 3.4 (mantido: diz o mesmo,
  mais curto).

### Flyway 10+: cada banco é um módulo

Desde o Flyway 10, o suporte a cada banco é uma dependência à parte; sem ela, o Flyway recusa o PostgreSQL ao subir
(`Unsupported Database`). Entrou antes do primeiro teste, pelas notas de versão:
`runtimeOnly 'org.flywaydb:flyway-database-postgresql'`.

### As tabelas do Spring Batch mudaram de forma (migration V31)

O Spring Batch 5 guarda os parâmetros de um jeito novo: uma coluna de texto para qualquer tipo
(`PARAMETER_VALUE`) e o tipo como nome de classe Java (`java.lang.String`), no lugar de `STRING_VAL`, `LONG_VAL`,
`DATE_VAL` e um código (`STRING`). O *step* ganhou `CREATE_TIME`. O próprio Spring Batch traz um script de migração
(`migration/5.0/migration-postgresql.sql`), mas ele só muda as colunas: **não converte o que já está gravado**.

Com o histórico antigo sem conversão, o banco esqueceria que um dia já foi pago. O Spring Batch reconhece "esse
dia já rodou" por uma chave (`JOB_KEY`), o MD5 dos parâmetros, e o formato do texto que entra no MD5 mudou:

```
Batch 4:  yieldDate=2026-12-10;
Batch 5:  yieldDate={value=2026-12-10, type=class java.lang.String, identifying=true};
```

A V31 faz as três coisas: muda as colunas, converte os valores (`LONG` → `java.lang.Long`, com o número passado para
texto) e **recalcula a chave** de cada *run* no formato novo, em SQL. Parâmetro do tipo `DATE`, que o projeto
nunca usou, para a migration antes de mudar qualquer coisa: a conversão dele não é segura.

O `MigrationIntegrationTest` grava um dia pago como o Batch 4 deixaria e confere, depois da V31, que a chave é
exatamente a que o `DefaultJobKeyGenerator` do Batch 5 calcula. Sem o recálculo da chave, o teste falha (conferido).

### O histórico antigo deixou de ser lido (descoberto só de ponta a ponta)

O build estava verde, a V31 testada. Mesmo assim, o teste de ponta a ponta foi feito com as **duas** imagens sobre o
mesmo banco: a da etapa 1 pagou um dia pelo `/actuator/jobs`; a da etapa 2 subiu, aplicou a V31 e recebeu o mesmo
pedido.

```
POST /actuator/jobs/savingsYieldJob {"date":"2026-12-10"}  →  500
java.lang.IllegalArgumentException: Failed to deserialize object
    at org.springframework.batch.core.repository.dao.DefaultExecutionContextSerializer.deserialize
```

- **Causa**: o contexto de cada execução (onde o leitor parou) era gravado em **JSON** pelo Batch 4. O Batch 5 mudou
  o padrão para **serialização Java** (Base64) e não lê mais o JSON. Um dia que falhou antes da migração não
  recomeçaria.
- **Correção**: um bean `ExecutionContextSerializer` com o `Jackson2ExecutionContextStringSerializer`, que o Spring
  Boot usa no lugar do padrão. O contexto continua em JSON, legível no banco, e a aplicação não passa a ler objetos
  Java do banco (desserializar objetos Java de uma fonte externa é um caminho conhecido de ataque).
- **Teste novo**: `SavingsYieldIntegrationTest` falha um dia no meio, reescreve o contexto no formato do Batch 4 e
  confere que o reinício continua do último bloco. Sem o bean, ele falha (conferido).
- **Lição**: os testes de integração começam de um banco vazio. A migração de verdade parte de um banco com o
  histórico da versão anterior, e só rodar a versão anterior para criá-lo mostrou o problema.

### Spring Security 6: 400 virou 401

`AccessTokenIntegrationTest.shouldAnswerBadRequestWhenAddressIsSuspicious`: o endereço suspeito (`/accounts;x=1`) é
recusado pelo *firewall* com 400, encaminhado para `/error`, e esse encaminhamento agora também precisa de
autorização. Correção no `SecurityConfig` (ver "Antes e depois").

### Rota inexistente respondia 500

`AccessTokenIntegrationTest.shouldStillDescribeUnknownRoutesToWhoIsLoggedIn` e os testes que chamam o `/actuator`
na porta pública (que não tem essas rotas): esperavam 404, recebiam 500. Correção no `GlobalExceptionHandler`. A
resposta agora tem o formato de erro da API (`"message": "No endpoint GET /unknown."`), e não o do Spring Boot
(`"path": "/unknown"`); o teste foi ajustado a isso.

### A imagem Docker não subia

```
Error: Could not find or load main class org.springframework.boot.loader.JarLauncher
```

O lançador do jar mudou de pacote no Spring Boot 3.2 (`org.springframework.boot.loader.launch.JarLauncher`), e a
extração em camadas passou de `-Djarmode=layertools` para `-Djarmode=tools extract --layers --launcher`. Os testes
não pegam isso: só a imagem rodando.

### Mudanças de API nos testes

Nenhum teste foi enfraquecido. Os que mudaram:

| Teste | Mudança | Por quê |
|---|---|---|
| Controllers (`@WebMvcTest`) | `@MockBean` → `@MockitoBean` | `@MockBean` está marcado para remoção no Boot 3.4 |
| `IntegrationTest` | `@AutoConfigureMetrics` → `@AutoConfigureObservability`; `spring.redis.*` → `spring.data.redis.*` | Renomeados no Boot 3 |
| `AccessTokenIntegrationTest`, `OwnershipIntegrationTest` | `HttpStatus` → `HttpStatusCode` | `getStatusCode()` devolve a interface nova, que aceita códigos fora do enum |
| `ApiDocumentationIntegrationTest` | Não espera mais o 302 do atalho `/swagger-ui.html` | O cliente HTTP dos testes passou a seguir redirecionamentos; o teste continua conferindo que a página abre |
| `ApiDocumentationIntegrationTest` | `fields()` → `properties()` | `JsonNode.fields()` foi marcado como obsoleto nas versões recentes do Jackson 2 |
| `CleanupIntegrationTest` | `string_val` → `parameter_value` | Coluna renomeada (V31) |
| `InterruptedJobRecoveryTest`, `JobsEndpointTest` | `Date` → `LocalDateTime`; construtores de `JobExecution` | API do Batch 5 |
| `SavingsYieldWriterTest` | `new Chunk<>(...)` | O escritor recebe `Chunk` |

### Avisos que sumiram

- `Jackson2JsonRedisSerializer.setObjectMapper` (marcado para remoção): o `ObjectMapper` vai no construtor.
- `HHH90000025: PostgreSQLDialect does not need to be specified explicitly`: o Hibernate 6 descobre o dialeto
  sozinho; a propriedade saiu do `application-dev.yml`.
- `application.yml` conferido contra os metadados de configuração do Boot 3.5 (o arquivo que lista cada propriedade,
  com as obsoletas e as substitutas): nenhuma propriedade obsoleta ou desconhecida.

### O que ficou (débitos)

- **Logback 1.5** avisa, ao subir, que o *appender* do formato não escolhido (`text` no container) não é usado. É uma
  linha fora do JSON, como a do agente do OpenTelemetry (débito #49). Criar só o *appender* escolhido exige um `<if>`:
  o antigo precisa da biblioteca Janino, e o novo, sem Janino (Logback 1.5.20+), não foi reconhecido pelo configurador
  do Spring Boot 3.5 (a aplicação nem subiu).
- **Métrica do Spring Batch**: o Spring Batch 5.2 registra `spring.batch.job.active` com dois conjuntos de *tags*, e o
  Prometheus recusa o segundo (um aviso no log). O painel e os alertas não usam essa métrica.

## Vulnerabilidades

Com o Spring Boot 3.5.16 (a última 3.5), o OSV-Scanner encontrou 39 vulnerabilidades. 36 têm correção **na mesma
linha** das bibliotecas, então subiram pela propriedade de versão do próprio Boot:

```groovy
ext['postgresql.version'] = '42.7.15'
ext['tomcat.version'] = '10.1.63'
ext['jackson-bom.version'] = '2.21.10'
ext['netty.version'] = '4.1.142.Final'
ext['rabbit-amqp-client.version'] = '5.39.0'
ext['commons-lang3.version'] = '3.18.0'
ext['log4j2.version'] = '2.25.6'
```

Sobraram **3**, todas no Spring Framework 6.2, com correção gratuita só na 7.0.9 (Spring Boot 4): HTML com
`EscapedErrors`, `XsltView` e *Server-Sent Events* com fragmentos de *view*. A API não tem *views* nem SSE, então
nenhuma alcança a aplicação. O `osv-scanner.toml` foi de 49 para 3 entradas.

## Ao fim da etapa

- `./gradlew build`: **560 testes, 0 falhas** (557 do ponto de partida, mais 2 da V31 e 1 do reinício com histórico
  do Batch 4). O tempo variou entre 1 min 40 s e 2 min 50 s na mesma máquina, então não dá para dizer que mudou.
- Imagem Docker numa rede descartável com PostgreSQL, RabbitMQ e Redis próprios: `healthy`;
  **`smoke-test.sh` passou nos 12 passos**.
- Atualização de um banco com histórico do Batch 4 (imagem da etapa 1, depois a da etapa 2): o dia já pago responde
  `COMPLETED` sem pagar de novo, a execução antiga é lida pelo `GET /actuator/jobs/savingsYieldJob/1`, e um dia novo
  roda.
- Monitoramento: todas as métricas usadas pelo painel e pelos alertas continuam com o mesmo nome no
  `/actuator/prometheus` (o Micrometer 1.15 usa o cliente 1.x do Prometheus, que mudou o formato, não os nomes).
- Vulnerabilidades aceitas: **49 → 3**.
