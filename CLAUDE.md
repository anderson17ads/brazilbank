# CLAUDE.md — Brazil Bank

Guia para o Claude Code (e para qualquer dev) trabalhar neste repositório.
Contexto de negócio, roadmap e débitos técnicos: @docs/project-context.md

## Sobre o projeto

Simulação de um banco digital construída para **estudo de Java** e como **portfólio profissional**.
O código será lido por recrutadores e outros devs, então **clareza e consistência valem mais que esperteza**.
No futuro o projeto deve lidar com **alto volume de processamento** (transações, extratos, processamento em lote/assíncrono).

O autor está aprendendo Java: ao propor uma mudança, **explique o porquê** (princípio SOLID, regra da arquitetura, recurso da linguagem) de forma breve e didática.

## Stack

| Tecnologia | Versão | Observação |
|---|---|---|
| Java | **25** (toolchain Gradle; o próprio Gradle também roda em 25: `gradle/gradle-daemon-jvm.properties`) | Migrado do Java 8 (`docs/migration/`). O que usar da linguagem: ver "Recursos do Java 25 no projeto" |
| Spring Boot | 4.2.1 | *Starters* por módulo (ex.: `starter-webmvc`, `starter-rabbitmq`, `starter-batch-jdbc`). Usa `jakarta.*`, **não** `javax.*` (só `javax.crypto`, que é do próprio Java) |
| Spring Data JPA / Hibernate | via Boot (Hibernate 7.4) | Somente na camada `adapters/outbound`. Query nativa com `@NativeQuery`. `open-in-view: false` |
| Bean Validation | `jakarta.validation` | Somente nos DTOs de entrada |
| PostgreSQL | 14 (Docker) | `docker-compose.yml` + variáveis no `.env` (copiar de `.env.example`). Driver JDBC 42.7 (via Boot) |
| Flyway | 12.11 (via Boot) | Migrations em `src/main/resources/db/migration`. Hibernate com `ddl-auto: validate`. Precisa do `spring-boot-starter-flyway` e do módulo `flyway-database-postgresql` |
| RabbitMQ | 4.0 (Docker) | Spring AMQP 4.2, via Boot (`starter-rabbitmq`; o `starter-amqp` é o protocolo AMQP 1.0). Configuração em `application.yml` (`spring.rabbitmq`, `outbox.scheduler`) |
| Redis | 7.4 (Docker) | Cache (`spring-boot-starter-data-redis` + `starter-cache`). Configuração em `application.yml` (`spring.data.redis`, `cache.*`) e em `infrastructure/config/cache`. Só TLS (certificados de `redis/tls/generate-certs.sh`) e só o usuário da API (`brazilbank`, senha `REDIS_PASSWORD` no `.env`), limitado às chaves e aos comandos do cache e do limite (`redis/redis.conf`). *Circuit breaker* do Resilience4j 2.3 (só o módulo `resilience4j-circuitbreaker`, sem o *starter* nem anotações) |
| Spring Batch | 6.1 (via Boot, `starter-batch-jdbc`) | Jobs em lote (ex.: rendimento da poupança). Tabelas criadas pelas migrations V26, V31 e V32 (`initialize-schema: never`). Montado pelo Spring Boot: **sem** `@EnableBatchProcessing`, que desliga essa configuração. Jobs iniciados pelo `JobOperator`. Contexto das execuções em JSON (`BatchConfig`). Sem o `-jdbc`, o histórico ficaria em memória |
| Spring Security | 7.2 (via Boot) | Hash de senha e tokens JWT (`starter-oauth2-resource-server`). `JWT_SECRET` é obrigatório no `.env` |
| Spring Mail | via Boot (`starter-mail`, Angus Mail 2.0) | E-mails ao cliente (código da recuperação de senha) pelo SMTP, só com STARTTLS e conferindo o certificado (*bundle* `mail`; certificados locais de `mailpit/tls/generate-certs.sh`). Localmente, o Mailpit do `docker-compose` (`localhost:8025`). `MAIL_PASSWORD` é obrigatório no `.env` |
| Lombok | via Boot | **Apenas** nas entidades JPA. DTOs são `record` |
| Gradle | 9.9 (wrapper) | |
| Testes | JUnit 6 + Mockito + AssertJ | Vêm com `spring-boot-starter-test`; o Mockito é ligado como agente da JVM dos testes (`mockitoAgent` no `build.gradle`) |
| Testcontainers | 2.0 (via Boot) | PostgreSQL, RabbitMQ e Redis descartáveis nos testes de integração |
| springdoc-openapi | 3.3 | Swagger UI em `/swagger-ui.html`. A 3.x é a do Spring Boot 4 |
| Actuator + Micrometer | via Boot | Saúde e métricas (Prometheus) na porta de gestão `8081`, nunca na pública, só com TLS (certificados de `management/tls/generate-certs.sh`, conferidos pelo Prometheus, pelo *healthcheck* e pelo `curl --cacert`). Expor um endpoint novo do Actuator é decisão de segurança; o que altera algo (ex.: `/actuator/jobs`) exige um operador, cada um com a sua conta (`OperatorSecurityConfig`, HTTP Basic, arquivo `operators.htpasswd`, relido quando muda; cada senha errada vai para o log e para a métrica do alerta `OperatorLoginFailures`), e saúde e métricas ficam abertas para o monitoramento |
| Prometheus + Grafana | 3.5 / 12.1 (Docker) | Profile `monitoring`. Configuração, alertas e painel em `monitoring/` (versionados; não editar o painel pelo navegador) |
| Alertmanager + Mailpit | 0.35 / 1.35 (Docker) | Profile `monitoring` (o Mailpit sobe sempre: a API também envia e-mails). Envia os alertas por e-mail e pelo Slack, conforme o `severity` (`monitoring/alertmanager/alertmanager.yml`). Localmente, todo destino é falso e fica na máquina: o Mailpit (servidor de e-mail que exige login; mensagens em `localhost:8025`), um Slack falso (nginx 1.30 que registra cada mensagem, `monitoring/slack`) e o *dead man's switch* falso do `Watchdog` (`monitoring/dead-mans-switch`). Para produção, só os arquivos de segredo e o `smtp_smarthost` mudam |
| Tracing | Agente do OpenTelemetry 2.34 + API 1.69 / Collector 0.167 + Jaeger 2.23 (Docker) | O agente é ligado na JVM (`-javaagent`) pelo `bootRun` e pelo `Dockerfile`; envia os *traces* só com `OTEL_TRACES_EXPORTER=otlp`, ao Collector, que decide quais vão ao Jaeger (`monitoring/otel-collector`). Os dois no profile `monitoring` |
| Logs | Logback 1.6 + logstash-logback-encoder **9.0** (a do Jackson 3) | `logback-spring.xml` inclui `logging/<LOG_FORMAT>.xml`: `text` (padrão) ou `json` (imagem Docker). No contêiner, toda linha é JSON desde a primeira |
| Docker | imagem `eclipse-temurin:25` (Ubuntu `noble`) | `Dockerfile` em duas etapas (compila com JDK, roda com JRE), sem root. Serviço `brazilbank-app` no `docker-compose.yml`, só com `--profile app` |
| CI | GitHub Actions | `.github/workflows/ci.yml`: `./gradlew build` e `docker build` a cada push na `master` e em pull requests; o job `dependencies` (OSV-Scanner) procura vulnerabilidades no `gradle.lockfile` também toda semana |

## Comandos

```bash
docker-compose up -d          # sobe o PostgreSQL, o RabbitMQ, o Redis e o Mailpit (e-mails em localhost:8025)
./gradlew bootRun             # roda a API (porta 8080, profile dev)
docker-compose --profile app up -d --build   # roda a API em container, junto com o banco e o RabbitMQ
docker-compose --profile monitoring up -d    # Prometheus (9090), Grafana (3000), Alertmanager (9093), Mailpit (8025), Collector (4318) e Jaeger (16686), em localhost
OTEL_TRACES_EXPORTER=otlp ./gradlew bootRun  # roda a API enviando os traces ao Collector (e dele ao Jaeger)
./gradlew build               # compila + todos os testes (precisa do Docker ligado)
./gradlew test                # testes unitários e web, sem Docker
./gradlew integrationTest     # testes de integração com PostgreSQL e RabbitMQ reais (precisa do Docker ligado)
./gradlew test --tests "*CreateCustomerServiceTest"   # um teste
./gradlew dependencies --write-locks   # atualiza o gradle.lockfile depois de mudar uma dependência
```

No Windows/PowerShell use `.\gradlew.bat`.

## Arquitetura hexagonal (Ports & Adapters)

Pacote raiz: `br.com.anderson17ads.brazilbank`

```
domain/                    Núcleo. Java puro, sem framework.
  <modulo>/                Entidade, Value Objects, Repository (porta de saída), enums, Factory (só quando a criação tem lógica)
  <modulo>/policy/         Regras de negócio isoladas (uma regra por classe)
  exception/               Exceções de domínio
  shared/                  Tipos genéricos do domínio, sem framework (ex.: PageResult)
application/               Orquestração dos casos de uso. Java puro.
  port/                    Portas da aplicação que não são repositórios (ex.: UnitOfWork = transação de banco, TransferEventOutbox = eventos a anunciar)
  command/<modulo>/        Objetos de entrada imutáveis dos casos de uso
  usecase/<modulo>/<acao>/ XxxUseCase (porta de entrada) + XxxService (implementação)
adapters/
  inbound/                 Quem chama a aplicação (HTTP)
    controllers/           @RestController — só traduz HTTP <-> use case
    dto/<modulo>/          Request/Response (record + Bean Validation + @JsonProperty)
    mapper/                Request -> Command, Domain -> Response
    paths/ApiPaths         Constantes de rotas
    listeners/             @RabbitListener — o "controller" da fila: só traduz mensagem -> use case
    messages/              Mensagens recebidas, só com os campos que o consumidor usa
    security/              @LoggedInCustomerId — entrega ao controller o id de quem enviou o token
    schedulers/            @Scheduled — só chama um use case (ou dispara um job) de tempos em tempos
    batch/                 Spring Batch — leitor, escritor e tasklets só chamam use cases; JobStarter dispara qualquer job; JobHistory lê o histórico
    logging/               RequestIdFilter — id de cada requisição (X-Request-Id) no log e log de acesso
    ratelimit/             RateLimitInterceptor — limite de requisições por endereço (ex.: login), antes do controller
    metrics/               MeterBinder — o "controller" das métricas: o Prometheus pergunta, ele chama um use case
    management/            Endpoints próprios do Actuator (porta de gestão), ex.: JobsEndpoint roda um job à mão
  outbound/                O que a aplicação chama (banco)
    entities/              JpaXxxEntity (@Entity)
    repositories/<modulo>/ JpaXxxRepository (Spring Data) + JpaXxxRepositoryAdapter (implementa a porta do domínio)
    security/              Hash de senha e emissão de token (implementam PasswordHasher e AccessTokenIssuer)
    mail/                  Envio de e-mail pelo SMTP (ex.: o código da recuperação de senha)
    messaging/             Envio ao RabbitMQ (implementa MessagePublisher)
    tracing/               OutboxTracing — leva o trace da operação através do outbox (OpenTelemetry)
    cache/                 Decoradores de repositório com cache (ex.: CachingCustomerRepository) e o formato gravado no Redis
    ratelimit/             Contagem do limite por endereço no Redis (RedisRateLimiter)
    messages/              Mensagens lidas por outros sistemas (JSON em snake_case), separadas dos eventos do domínio
    mapper/                JpaEntity <-> Domain, Event -> Message
infrastructure/
  config/<modulo>/         @Configuration que instancia os beans (Policy, Repository, UseCase, Factory)
  exception/               GlobalExceptionHandler (@RestControllerAdvice)
  transaction/             SpringUnitOfWork (implementa a porta UnitOfWork com TransactionTemplate)
```

### Regra de dependência (inegociável)

```
adapters  ──►  application  ──►  domain
infrastructure ──► (todos, apenas para montar os beans)
```

- `domain` **não importa nada** de `application`, `adapters`, `infrastructure`, Spring, JPA, Jackson ou Lombok.
- `application` importa apenas `domain` (e `java.*`).
- Classes de `domain` e `application` **não têm anotações Spring** (`@Service`, `@Component`, `@Autowired`...). Elas são registradas como `@Bean` em `infrastructure/config/<modulo>/`.
- Controllers nunca acessam repositórios diretamente; sempre passam por um use case.
- Entidades JPA nunca saem da camada `adapters/outbound`; entidades de domínio nunca são serializadas direto na API (use Response DTO).

### Fluxo de uma requisição

```
HTTP -> Controller -> InboundMapper.toCommand(request) -> XxxUseCase.execute(command)
     -> Policies.validate(...) -> new Entidade(...) / entidade.comportamento(...) -> Repository (porta)
     -> JpaRepositoryAdapter -> OutboundMapper -> JpaRepository -> PostgreSQL
     <- Domain <- InboundMapper.toResponse(domain) <- ResponseEntity
```

## Convenções de nomenclatura

| Artefato | Padrão | Exemplo |
|---|---|---|
| Porta de entrada | `<Acao><Modulo>UseCase` | `CreateCustomerUseCase` |
| Implementação do use case | `<Acao><Modulo>Service` (*application service*, sem `@Service`) | `CreateCustomerService` |
| Command | `<Acao><Modulo>Command` | `CreateCustomerCommand` |
| Porta de saída | `<Modulo>Repository` (no `domain`) | `CustomerRepository` |
| Adapter de persistência | `Jpa<Modulo>RepositoryAdapter` | `JpaCustomerRepositoryAdapter` |
| Entidade JPA | `Jpa<Modulo>Entity` | `JpaCustomerEntity` |
| Regra de negócio | `<Descricao>Policy`, método `validate(...)` ou `generate()` | `MaxAccountsPerCustomerPolicy` |
| Mappers | `Inbound<Modulo>Mapper` / `Outbound<Modulo>Mapper` | `InboundCustomerMapper` |
| DTOs | `<Modulo>Request` / `<Modulo>Response` | `CustomerRequest` |
| Config de beans | `<Modulo><Tipo>Config` | `CustomerUseCaseConfig` |

- Código, nomes, mensagens de erro e commits em **inglês**. Documentação pode ser em português.
- JSON da API em **snake_case** via `@JsonProperty` (ex.: `birth_date`, `customer_id`).
- Commits curtos no imperativo/gerúndio em inglês, seguindo o histórico (`Creating ...`, `Adding ...`).

## Recursos do Java 25 no projeto

O projeto foi escrito em Java 8 e migrado para o 25 (`docs/migration/`). O que vale a partir da etapa 4:

- **`record`** para dado imutável que só leva valores de uma camada a outra, sem identidade nem regra: `Command`,
  Request/Response, mensagens, valor do cache, tipos pequenos das portas (ex.: `AccessToken`, `OutboxMessage`).
  - O acesso é pelo nome do componente: `command.accountId()`, não `getAccountId()`.
  - O `toString()` do record mostra **todos** os componentes. Record com senha, token, CPF ou e-mail escreve o próprio
    `toString()`, mascarando esses valores; o `SensitiveRecordToStringTest` confere todos os records sozinho.
  - Validação dos DTOs: as anotações (`@NotNull`, `@JsonProperty`, `@Schema`) vão nos componentes.
- **Não é record**:
  - entidade do domínio: tem identidade, comportamento e dois construtores (criação e reconstrução);
  - Value Object: construtor privado e métodos de criação com nome (`Money.of`), e o construtor de um record é sempre
    público;
  - entidade JPA: o Hibernate precisa de construtor vazio e campos alteráveis (é o único lugar com Lombok);
  - classe que só pode nascer de outro objeto (ex.: `TransferCompletedEvent.of(transfer)`, construtor privado);
  - classe cujo acesso difere do valor guardado (ex.: `ListTransactionCommand.getAfter()` devolve `Optional` de um
    campo que pode ser `null`; o acesso de um record devolve sempre o próprio tipo do componente).
- **Text blocks** (`"""`) para SQL e textos de várias linhas. Linha que continua na seguinte termina com `\`.
- **`instanceof` com pattern** (`if (cause instanceof ConstraintViolationException violation)`), sem *cast* depois.
- **Coleções imutáveis**: `List.of`/`Set.of`/`Map.of`, `List.copyOf` e `stream.toList()`. Elas não aceitam `null`
  (lançam exceção); lista que pode ter `null` usa `Arrays.asList`. Quem precisa alterar a lista cria uma `ArrayList`.
- **`Optional`**: `isEmpty()` no lugar de `!isPresent()`. Para falta de valor que é erro de negócio, continua
  `orElseThrow(() -> new XxxException(...))`: o `orElseThrow()` sem argumento lança `NoSuchElementException`, que vira
  500 em vez da resposta certa.
- **Strings**: `isBlank()` (considera os espaços Unicode, que o `trim()` não tira) e `strip()`.
- **`var`**: só quando o tipo está escrito na mesma linha (`var accounts = new ArrayList<Account>()`). Se esconde o
  tipo (`var result = useCase.execute(command)`), tipo explícito: quem lê o código no GitHub não tem a IDE para
  descobrir.
- **Ainda não usados**, até aparecer um caso que peça: *switch* com *pattern*, `sealed`, *virtual threads*
  (`spring.threads.virtual.enabled`; com o *pool* de 10 conexões do banco (o padrão do Hikari) e os *locks*, mais *threads* só esperariam
  mais na fila).

Continuam: lambdas, *method references*, Streams, `Optional` como retorno (nunca como campo ou parâmetro) e
`java.time`.

## Clean Code e SOLID no projeto

- **SRP**: uma regra de negócio = uma `Policy`; um caso de uso = uma classe com um único método `execute`.
- **OCP**: nova regra entra como nova `Policy` injetada, sem alterar as existentes.
- **DIP**: use cases dependem de interfaces do `domain` (`CustomerRepository`), nunca de `Jpa*`.
- **ISP**: cada use case tem sua própria interface; controllers injetam só o que usam.
- Injeção **sempre por construtor**, campos `private final`. Nada de `@Autowired` em campo.
- Métodos pequenos, nomes que revelam intenção, sem comentários óbvios, sem números mágicos (use constantes).
- Dinheiro no `domain` é sempre o Value Object `Money` (`domain/shared`): imutável, no máximo 2 casas, sempre com escala 2 (por isso `equals` funciona). `BigDecimal` só nas bordas (DTO, Command, entidade JPA), nunca `double`/`float`; a conversão `Money.of(...)` acontece no use case, antes de abrir a transação.
- Value Objects têm construtor privado e métodos de criação com nome (ex.: `AccountNumber.fromSequence(...)` para um número novo, `AccountNumber.restore(...)` para um já gravado). Na borda (Response, entidade JPA) viram tipo simples com `getValue()`/`getAmount()`.
- Dados pessoais (ex.: CPF) não vão completos para logs nem mensagens de erro: o Value Object mascara no `toString()`; o valor real só sai por `getValue()`.
- Senha e segredo nunca aparecem em log, resposta ou mensagem de erro: `Password.toString()` é mascarado, os records com senha ou token escrevem o próprio `toString()` e só o hash é gravado. Segredo não tem valor padrão no código: sem ele, a aplicação não sobe (ex.: `JWT_SECRET`, `REDIS_PASSWORD`, `CACHE_ENCRYPTION_KEY`, `MAIL_PASSWORD`, o arquivo `operators.htpasswd`). Acesso de pessoas é uma conta por pessoa, nunca uma senha dividida: o log diz quem fez, e tirar o acesso de uma não muda o das outras. Senha passada a um processo não vai como argumento, que aparece no `ps` (ver `redis/start.sh`).
- Senha que atravessa a rede vai sempre com TLS, também dentro da rede interna (ex.: a dos operadores na porta de gestão). Tentativa de senha errada em qualquer porta deixa rastro: log (sem a senha, e com o nome só quando ele existe) e métrica com alerta.
- Serviço que guarda dado pessoal ou senha só é alcançado com TLS, verificando o certificado (quem o assinou e o nome), e a API entra nele com um usuário só com o que ela usa (ex.: o ACL do `redis/redis.conf`, sem `FLUSHALL`, `KEYS` nem `CONFIG`). O que vai para o Redis é cifrado (AES-GCM, `CacheCipher`, chave `CACHE_ENCRYPTION_KEY`, que nunca vai para o Redis) e leva dentro o id da chave e a própria validade: o decorador recusa um valor que não é daquela chave ou que já venceu, e o lê do banco. Comando ou chave nova do Redis na API entra no ACL, e o `RedisAccessIntegrationTest` prova o que fica de fora. O teste da funcionalidade confere que a chave existe de fato no Redis: recusada pelo ACL, a falha vira "não está no cache" e passaria despercebida.
- Log só em `adapters` e `infrastructure` (SLF4J), nunca em `domain`/`application`. Nada de `System.out`: no container, toda linha precisa ser JSON.
- Valor que alguém vai querer filtrar vai como campo (`kv("status", 201)` do `StructuredArguments`), não só no texto. Contexto que vale para várias linhas (ex.: `request_id`, `transfer_id`) vai no `MDC`, sempre removido num `finally`.
- Nunca logar corpo de requisição, query string, token, senha, e-mail ou CPF completo.
- *Tracing* é do agente do OpenTelemetry: HTTP, banco e RabbitMQ já aparecem sem código. A API do OpenTelemetry só entra nos adaptadores, onde o agente não enxerga (ex.: o evento do outbox guarda o `traceparent` e o envio continua o mesmo *trace*), nunca em `domain`/`application`. Trabalho assíncrono novo (outra tabela de pendências, outro agendador) precisa levar o *trace* do mesmo jeito.
- O Collector guarda todo *trace* com erro ou lento e uma amostra dos outros (*tail sampling*). Por isso, falha capturada sem relançar (ex.: o agendador que tenta de novo na próxima vez) marca o *span* como erro (`RunFailure.markInTrace`): senão o *trace* parece um sucesso e pode ser descartado. Regra nova de amostragem: conferir com `monitoring/otel-collector/check-config.sh`, que o CI roda.
- Cache é um **decorador da porta de saída** (ex.: `CachingCustomerRepository implements CustomerRepository`, em `adapters/outbound/cache`), montado no `infrastructure/config`: o use case não sabe que ele existe. Nada de `@Cacheable` em `domain`/`application`.
- Só vai para o cache o que pode ficar um pouco velho sem dar resposta errada (ex.: dados do cliente), ou o que tem o banco como verdade e um tempo de vida curto (ex.: se a sessão foi encerrada, 1 minuto). Saldo, extrato, verificação de existência ou de limite e o que é lido dentro de um lock vêm **sempre** do banco.
- O cache nunca é necessário: toda falha dele (Redis fora, valor ilegível) é tratada como "não está no cache" e a leitura vai ao banco. Por isso o `spring.redis.timeout` é curto e o *readiness* não depende do Redis. A leitura e a escrita passam pelo *circuit breaker* (`CacheCircuitBreaker`): com o Redis falhando, ele nem é tentado por um tempo. A remoção não passa: pulada, deixaria a versão velha no Redis para quando ele voltasse. O limite por endereço usa o mesmo *circuit breaker*: ele vigia o Redis, não o cache.
- O que vai para o Redis é uma classe própria (`Cached<Modulo>`, JSON cifrado, com o id e o `valid_until`), nunca a entidade do domínio, e cada cache tem o seu tempo de vida (`cache.<nome>.time-to-live`). Gravar a entidade escreve a versão nova no cache (depois do commit), e a leitura que vem do banco grava com `putIfAbsent` (`SET NX`): assim uma leitura atrasada nunca devolve a versão velha ao cache. Só remover a cópia deixaria a chave vazia para ela.
- Métricas usam a API do **Micrometer** (`MeterRegistry`), nunca a biblioteca de um fornecedor: o destino (Prometheus, Datadog...) é só uma dependência.
- Métrica de negócio nova: um `MeterBinder` em `adapters/inbound/metrics` que chama um use case; métrica lida do banco é `Gauge` (calculada só quando o Prometheus coleta). Se ela merecer painel ou alerta, atualizar `monitoring/`.
- Todo alerta tem `severity`: `critical` (alguém precisa agir agora; vai para o plantão a cada hora) ou `warning` (olhar hoje; vai para o time a cada 12 horas). A exceção é o `Watchdog` (`severity: none`), que dispara sempre e vai só ao *dead man's switch*: se ele parar de chegar, o Prometheus ou o Alertmanager pararam. Quem recebe é decidido no Alertmanager, nunca no alerta. Alerta novo ganha teste em `monitoring/prometheus/alerts-test.yml` (dispara quando deve e não dispara antes), rodado pelo CI com `promtool test rules`. Segredo (senha do SMTP, URL do Slack, endereço do *dead man's switch*) entra por arquivo (`*_file`), nunca escrito no YAML.
- Rota em que o risco é adivinhar (ex.: login) tem limite por endereço (`RateLimitInterceptor`, contado no Redis para todas as instâncias), além da regra de negócio (a trava por e-mail). O endereço é o da conexão (`getRemoteAddr`), nunca um cabeçalho que o cliente escreve (`X-Forwarded-For`); atrás de um *proxy*, só com `server.forward-headers-strategy` e a lista dos *proxies* confiáveis. O endereço é dado pessoal: o Redis guarda só o hash. Sem o Redis, o limite deixa passar (a trava por e-mail, no banco, continua). Rota pública que cria linhas no banco (ex.: o cadastro) também tem limite por endereço.
- Trava que qualquer um pode disparar contra outra pessoa (ex.: a do e-mail no login) não pode tirar dela o que ela já usa: o login com o token de um aparelho confiável (`TrustedDevice`) conta as falhas no aparelho, não no e-mail. A contagem e a trava são uma regra só (`LoginFailures`), usada pelos dois.
- Sessão = token de acesso curto (JWT de 15 minutos, com o id da sessão na claim `sid`) + *refresh token* opaco (só o SHA-256 no banco, vale uma vez, e o reuso encerra a sessão). A sessão encerrada no banco recusa na hora os tokens de acesso dela (`ActiveSessionValidator`, a cada requisição); a resposta fica 1 minuto no cache (`CachingRefreshTokenRepository`), e o que falta no cache vem do banco. Token emitido pela aplicação sempre leva a sessão. O que precisa cortar o acesso de alguém (logout, encerrar uma sessão pela lista `/auth/sessions`, troca de senha e, no futuro, bloqueio da conta) revoga os *refresh tokens*, travando antes a credencial do cliente, a linha "dona" deles. A troca e a recuperação de senha também esquecem os aparelhos confiáveis, **antes** de revogar as sessões: um login por aparelho em andamento termina antes, e a sessão dele é revogada junto.
- E-mail ao cliente nunca sai durante a requisição: ela só grava, no banco, que um e-mail é devido (ex.: a linha de `password_resets`), e um agendador o envia (`PasswordResetEmailScheduler`), tentando de novo quando o servidor de e-mail falha. Só clientes recebem, e esperar o servidor faria o tempo da resposta revelar quem é cliente. O segredo do e-mail (ex.: o código) nasce na hora do envio, nunca fica esperando no banco, e o envio não acontece dentro de um `unitOfWork` (seguraria o lock e a conexão). O log e o *trace* nunca têm o endereço nem o segredo enviado. Código curto (que alguém digita) é guardado com hash lento (BCrypt), nunca SHA-256.
- A API é **fechada por padrão**: todo endpoint exige token (`SecurityConfig`). Rota pública é exceção: entra na lista do `SecurityConfig`, no `AccessTokenIntegrationTest` e leva `@SecurityRequirements` vazio no controller (tira o cadeado no Swagger).
- Cada cliente só acessa o que é seu. O id de quem está logado vem do token (`@LoggedInCustomerId` no controller), **nunca** do corpo ou da URL, e é o primeiro campo do `Command`. Use case que recebe o id de uma conta chama `CheckAccountOwnerPolicy` **antes** de travar ou ler qualquer coisa.
- Recurso de outra pessoa responde **404**, igual ao que não existe (nunca 403, que confirmaria a existência). O `OwnershipIntegrationTest` tenta, como outro cliente, todas as rotas com `{id}`; rota com um tipo novo de recurso precisa ser ensinada a ele.
- IDs são `UUID`. Datas com `java.time` (`LocalDate`, `LocalDateTime`).
- Não retornar `null` de use cases: lançar exceção de domínio (ex.: not found) ou retornar `Optional`.
- Erros de negócio devem ser subclasses de `DomainException`; o `GlobalExceptionHandler` converte em resposta HTTP.
- Use case que grava **mais de um agregado** (ex.: conta + transação) roda dentro de `unitOfWork.execute(...)`: tudo é gravado ou nada é. Nunca `@Transactional` em `domain`/`application`.
- Trabalho lento que não usa o banco (hash de senha, chamada a outro sistema) fica **fora** do `unitOfWork`. Com o `open-in-view` desligado, a conexão volta ao *pool* ao fim de cada consulta ou transação; ligado, ela ficaria presa até a resposta, e o *pool* tem só 10 (`DatabaseConnectionIntegrationTest`). Por isso, nada de relacionamento *lazy* lido fora do adapter.
- Exceção lançada **dentro** do `unitOfWork` desfaz tudo o que ele gravou. Se algo precisa ficar gravado mesmo quando a operação falha (ex.: a tentativa de login errada), o `unitOfWork` devolve o resultado como valor e a exceção é lançada depois (ver `LoginService`).
- Job do Spring Batch é adaptador de entrada: o leitor e o escritor só chamam use cases, e a regra fica no domínio. O que identifica a execução (ex.: o dia) é parâmetro do job, para o Spring Batch recusar repetir o que já terminou.
- Job disparado por HTTP nunca prende a requisição até o fim: `JobStarter.startInBackground` cria a execução (as recusas do Spring Batch ainda respondem na hora) e a roda noutra *thread*; a resposta é 202 com o `execution_id`, consultado por `GET`. Quem precisa do resultado para continuar (os agendadores) usa `start`, que espera.
- Execução interrompida (processo morto) fica `STARTED` no histórico do Spring Batch e travaria o job: o `InterruptedJobRecovery` a marca `FAILED` quando nada é gravado há `jobs.recovery.stale-after`. Por isso, um bloco (*chunk*) ou lote de limpeza nunca pode demorar perto desse tempo.
- Todo item de um job é **idempotente** (ex.: um rendimento por conta e por dia, com `UNIQUE`): um job reiniciado, ou rodando em duas instâncias, nunca aplica o mesmo item duas vezes. O leitor guarda a posição no `ExecutionContext` (`update`), para o reinício continuar do último bloco gravado; leitura sempre por *keyset* ("depois do id X"), nunca por *offset*.
- Apagar ou alterar muitas linhas (limpeza, migração de dados): sempre em **lotes**, uma transação curta por lote (`PurgeTasklet`), nunca um `DELETE` de tudo de uma vez, que trava a tabela e demora a desfazer se falhar. No PostgreSQL: `DELETE ... WHERE id IN (SELECT id ... LIMIT n)`.
- Use case chamado pelo próprio banco (job, agendador), e não por um cliente, não tem `customerId` no `Command` nem chama `CheckAccountOwnerPolicy`.
- Adapter que traduz violação de `UNIQUE` usa `saveAndFlush`: dentro de um `unitOfWork`, o `save` só enviaria o `INSERT` no fim da transação, fora do alcance do `catch`.
- Operações que alteram o saldo carregam a conta com **lock pessimista** (`accountRepository.findByIdWithLock(...)`, dentro do `unitOfWork`): requisições simultâneas na mesma conta esperam a vez em vez de falhar. O `@Version` (lock otimista) continua como rede de segurança: se algum caminho alterar a conta sem lock, o conflito vira **409** em vez de sobrescrever o saldo.
- Avisar outros sistemas sobre algo que aconteceu = **outbox**: o evento (`<Fato>Event`, no `domain`, com nome no passado) é gravado em `outbox_events` dentro do mesmo `unitOfWork` da mudança. Nunca enviar mensagem direto do use case: uma queda entre gravar e enviar perderia o aviso, ou anunciaria algo que foi desfeito.
- A entrega de mensagens é **pelo menos uma vez**: todo consumidor é idempotente, com consulta prévia e `UNIQUE` no banco (ex.: `notifications (transfer_id, type)`). Cada consumidor tem a própria fila, com a sua *dead letter queue* (`<fila>.dlq`).
- Regra do tipo "conta e depois grava" (ex.: limite de contas por cliente) é vulnerável a corrida: dentro do `unitOfWork`, travar antes a linha "dona" do limite (ex.: `customerRepository.lockById(...)`, lock pessimista) e só então validar.
- Use case que trava **mais de uma linha** (ex.: transferência) trava sempre na mesma ordem (menor id primeiro), seja qual for o sentido da operação, para nunca haver deadlock.
- Operação que não pode ser repetida por engano (transferência, depósito, saque) exige o cabeçalho `Idempotency-Key`: a chave é gravada com o registro, `UNIQUE` no banco, e consultada depois do lock. Repetição devolve o registro original.
- Listagens são **paginadas**, com `size` limitado a `PageDefaults.MAX_SIZE` e ordenação com desempate único (ex.: `created_at DESC, id DESC`), coberta por índice.
  - Lista que cresce sem limite (extrato, notificações): **cursor** (*keyset*). A porta recebe o `PageCursor` do domínio (`created_at` e `id`, os campos da ordenação) e devolve `CursorPage`; a query usa `(a, b) < (:a, :b)` e pede `size + 1` linhas, sem `count(*)`. A API devolve `CursorPageResponse` com `next_cursor` opaco (`InboundPageMapper.toCursor`/`toResponse` e o `PageCursorCodec`, em `adapters/inbound/mapper`); cursor inválido responde 400.
  - Lista pequena (ex.: as contas de um cliente): `page`/`size` com `PageResult` (o `Pageable` do Spring fica no adapter) e `PageResponse`.
- Entidades têm dois construtores: o de **criação** valida as invariantes e marca `createdAt`; o de **reconstrução** (usado pelo mapper de persistência) só atribui. Datas mudam como efeito de comportamentos (ex.: `deposit` marca `updatedAt`), nunca por métodos públicos soltos.
- Valores monetários de entrada: no máximo 2 casas (garantido pelo `Money`) e maiores que zero (regra de cada entidade, ex.: `deposit`, `Transfer`). O sinal é regra de contexto, por isso fica fora do `Money`.

## Dependências

- Toda versão resolvida (inclusive as que vêm junto com outras) fica no `gradle.lockfile`, versionado. O build falha se ele estiver desatualizado: depois de mudar uma dependência, `./gradlew dependencies --write-locks`, no mesmo commit.
- O CI procura cada versão do `gradle.lockfile` na base do OSV e falha em vulnerabilidade conhecida que não esteja no `osv-scanner.toml`.
- Biblioteca com vulnerabilidade sobe pela propriedade de versão do Spring Boot (`ext['tomcat.version']`), ou, se o Boot não a gerencia, pelo `dependencyManagement` do `build.gradle`; nunca por `implementation` com versão solta. A versão nova precisa ser da mesma linha que o Spring Boot 4.2 escolheu (ex.: Tomcat 11.0.x, Jackson 3.1.x).
- Só entra no `osv-scanner.toml` o que não tem correção compatível com o Spring Boot 4.2, com o motivo: por que a falha não alcança esta aplicação (o recurso não é usado) ou por que o risco é aceito. Desligar o recurso que não usamos (ex.: `spring.servlet.multipart.enabled: false`) é melhor do que só anotar. Nunca aceitar sem ler o alerta, e tirar do arquivo o que deixar de aparecer.

## Banco de dados e migrations

- O schema só muda por **migration Flyway**: novo arquivo `V<n>__<descricao_em_ingles>.sql` em `src/main/resources/db/migration`.
- **Nunca editar** uma migration já commitada (o Flyway valida o checksum); corrigir sempre com uma nova versão.
- Ao alterar uma `JpaXxxEntity`, criar a migration correspondente no mesmo commit; o `ddl-auto: validate` faz a aplicação falhar ao subir se entidade e banco divergirem.
- Enums persistidos sempre com `@Enumerated(EnumType.STRING)`.
- Invariantes do domínio também viram restrições no banco (`NOT NULL`, `UNIQUE`, `CHECK`, chave estrangeira com índice): a regra no código evita o erro comum; a do banco garante sob concorrência ou bug.
- Migrations que transformam dados devem ser testadas contra um banco com dados, não só vazio (ver `MigrationIntegrationTest`).

## Testes

- Pasta `src/test/java` espelhando o pacote de produção.
- `domain` e `application`: testes unitários puros (JUnit 5 + Mockito), **sem** subir o Spring.
- Controllers: `@WebMvcTest` + `@AutoConfigureMockMvc(addFilters = false)` + `MockMvc`. Os filtros de segurança ficam fora: quem testa o token é o `AccessTokenIntegrationTest`. Com `@ExtendWith(LoggedInCustomer.class)`, o teste roda como se o cliente `LoggedInCustomer.ID` estivesse logado.
- Chamada HTTP em teste de integração: `RestTestClient` (o `TestRestTemplate` está marcado para remoção). `loggedInAs(customerId)` devolve um que já envia o token. Ele não segue redirecionamentos: o teste confere o 302 e pede o `Location`.
- Integração (`src/test/java/.../integration`): estende `IntegrationTest`, que sobe a aplicação inteira contra PostgreSQL, RabbitMQ e Redis do Testcontainers (o Redis com o mesmo `redis/redis.conf` do `docker-compose`; o cache é limpo antes de cada teste, como o administrador `RedisContainer.asAdmin()`, que só existe nos testes); nome `<Assunto>IntegrationTest`. Só para o que mock não prova: locks, restrições do banco, queries, migrations e o fluxo HTTP completo.
- Toda regra que depende de lock ou de `UNIQUE` tem teste de corrida com `Simultaneously.run(...)`.
- Os testes de integração desligam todos os agendadores (`*.scheduler.enabled=false`). Quem confere que eles estão ligados no `application.yml` de verdade é o `SchedulersConfigurationTest`, que acha sozinho toda classe com `@ConditionalOnProperty` em `adapters/inbound/schedulers`.
- Job do Spring Batch: os testes de integração disparam o dia que quiserem (`SavingsYieldJobLauncher.launch(dia)`; o agendador fica desligado) e simulam falha no meio com um *trigger* no banco, para provar o reinício.
- Nome: `<Classe>Test`, métodos `should<Resultado>When<Condicao>`; estrutura given / when / then.
- Toda nova Policy e todo novo UseCase deve vir acompanhado de teste.

## Skills disponíveis (`.claude/skills/`)

- `/new-use-case` — cria um caso de uso ponta a ponta (command, porta, implementação, bean, endpoint, DTOs, mappers, teste).
- `/new-domain-module` — cria um novo módulo/agregado de domínio (ex.: `transaction`) com todas as camadas.
- `/new-policy` — cria uma regra de negócio isolada e a pluga no use case.
- `/write-tests` — escreve testes unitários/web seguindo o padrão do projeto.
- `/review-architecture` — revisa as mudanças contra hexagonal, SOLID, Clean Code e os recursos do Java 25 adotados.

## Ao finalizar uma mudança

1. `./gradlew build` passa (compilação + testes). Mudança de JVM, framework ou imagem: também o `docs/migration/smoke-test.sh` contra a aplicação no container. Se a biblioteca grava dados próprios (ex.: o histórico do Spring Batch), rodar antes a versão anterior sobre o mesmo banco: os testes de integração começam de um banco vazio.
2. Nenhum import proibido em `domain`/`application`.
3. Novo endpoint documentado no `README.md` (seção "Example Endpoints") e no Swagger: `@Operation` e um `@ApiResponse` para o sucesso e para cada erro próprio. O 400, o 401 e o formato do erro vêm do `OpenApiConfig`; o `ApiDocumentationIntegrationTest` falha se faltar a descrição.
4. Débitos técnicos encontrados e não resolvidos anotados em `docs/project-context.md`.
