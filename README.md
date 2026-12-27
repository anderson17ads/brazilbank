# Brazil Bank

[![CI](https://github.com/anderson17ads/brazilbank/actions/workflows/ci.yml/badge.svg)](https://github.com/anderson17ads/brazilbank/actions/workflows/ci.yml)

**Brazil Bank** is a banking application built with **Java 25** and **Spring Boot 4**, following the **Hexagonal Architecture (Ports and Adapters)** approach.  
The goal of this project is to provide a clean, maintainable, and scalable design where business rules are completely decoupled from frameworks and external dependencies.

---

## 🚀 Features
- Business rules in a framework-free domain: each rule is its own policy class, tested without starting Spring
- REST API built with Spring Boot
- PostgreSQL integration using Spring Data JPA
- Login with hashed passwords and signed tokens (JWT); each customer only reaches their own data
- Sessions that end at once: after a logout or a password change, even the access tokens that have not expired are refused
- Login attempts limited per e-mail, per client address and per trusted device: whoever locks someone's e-mail on purpose does not lock them out of the devices they already use
- Password change confirmed by the current password, under the same attempt limit as the login
- Password reset with a one-time code sent by e-mail (SMTP; locally, Mailpit), for whoever forgot the password
- Asynchronous transfer notifications with RabbitMQ and the transactional outbox pattern
- Redis cache for customer reads, encrypted, which the API can live without: if Redis stops, reads go to the database
- Daily savings yield paid by a Spring Batch job, in chunks, restartable from where it stopped
- Nightly cleanup job that deletes old rows in small batches (sent outbox events, inactive login attempts, refresh tokens of ended sessions, forgotten trusted devices, expired password reset codes, job history)
- Alerts sent by e-mail and Slack with Alertmanager, routed by severity (critical to on-call every hour, warning to the team)
- Distributed tracing with OpenTelemetry and Jaeger: one trace follows a transfer from the HTTP request to the notification, across the outbox and RabbitMQ
- Domain-driven approach with `entities`, `value objects`, and `enums`
- Decoupled infrastructure layer for persistence and external adapters
- Java records for commands, DTOs and messages; Lombok only in the JPA entities

---

## 🛠 Tech Stack
- **Java 25**
- **Spring Boot 4.2**, migrated from Java 8 + Spring Boot 2.7 step by step: see [the migration log](docs/migration/README.md)
- **Spring Data JPA**
- **PostgreSQL**
- **RabbitMQ**
- **Redis** (cache)
- **Spring Batch** (batch processing)
- **Lombok** (JPA entities)
- **springdoc-openapi** (Swagger UI)
- **Gradle**
- **JUnit 6**, **Mockito** and **Testcontainers**
- **Spring Boot Actuator** and **Micrometer** (health and metrics)
- **Prometheus**, **Grafana** and **Alertmanager** (dashboards, alerts and alert e-mails)
- **Logback** with **logstash-logback-encoder** (JSON logs)
- **OpenTelemetry** Java agent and **Jaeger** (tracing)
- **Docker** (image of the API)
- **GitHub Actions** (CI) and **OSV-Scanner** (known vulnerabilities in the libraries)

---

## ⚙️ Setup

### 1. Clone repository
```bash
git clone https://github.com/your-username/brazilbank.git
cd brazilbank
```

### 2. Configure environment variables
Copy the example file and adjust the values (the `.env` file is not versioned):
```bash
cp .env.example .env
```
Four values are required, and neither the application nor Docker Compose starts without them:

- `JWT_SECRET`: the key that signs the login tokens. Generate it with `openssl rand -base64 32`.
- `REDIS_PASSWORD`: the password of Redis, which keeps customers' e-mails and CPFs in the cache. Generate it with
  `openssl rand -hex 32` (letters and digits only).
- `CACHE_ENCRYPTION_KEY`: the key that encrypts what goes to Redis, kept out of it. Generate it with
  `openssl rand -base64 32`. Changing it only empties the cache.
- `MAIL_PASSWORD`: the password of the API on the mail server, which sends the password reset codes. Locally, Mailpit
  is created with it. Generate it with `openssl rand -hex 32`.

Paste them in the `.env` file. The operators, who run a job by hand on the management port (see "Health and
metrics"), have a file of their own, one line per person. The API does not start without at least one:
```bash
cp operators.htpasswd.example operators.htpasswd
# Each operator creates their own line: it asks for the password (16 characters or more) without showing it,
# and prints "maria:$2y$12$...", which goes into operators.htpasswd
docker run --rm -it httpd:2.4-alpine htpasswd -nBC 12 maria
```
The file keeps only BCrypt hashes (the `htpasswd` format of Apache and nginx) and is not versioned. The API reads it
again whenever it changes: a new operator, or one removed, takes effect at the next request, without a restart. A
file changed into something invalid keeps the accounts it had (the log says why); at start, it stops the API. With
the API in Docker, edit the file in place (or `cp` over it): an editor that saves a new file and renames it would
leave the container still seeing the old one, until it is recreated. An older `.env`, from before these passwords, needs the new lines.

Redis only accepts TLS connections, so it needs a certificate, signed by a local authority that the API trusts. Create
them once (needs `openssl`, which comes with Git Bash on Windows):
```bash
sh redis/tls/generate-certs.sh
```
They stay in `redis/tls` (not versioned) for 825 days; after that, or to start over, run it again and restart Redis
and the API.

The management port (`8081`, health, metrics and the operators' jobs) only answers through TLS too, with a
certificate of its own (trusted by Prometheus, the Docker healthcheck and the operators' `curl`):
```bash
sh management/tls/generate-certs.sh
```
They stay in `management/tls` (not versioned), also for 825 days; to renew them, run it again and restart the API
and Prometheus.

The local mail server (Mailpit) only accepts e-mails through STARTTLS, as a real one should, with a certificate of its
own (trusted by the API and by Alertmanager, which refuse to send without it):
```bash
sh mailpit/tls/generate-certs.sh
```
They stay in `mailpit/tls` (not versioned), also for 825 days; to renew them, run it again and restart Mailpit, the
API and Alertmanager. With a mail provider whose certificate comes from a public authority, `MAIL_CA_CERT` points at
the system's list (`file:/etc/ssl/certs/ca-certificates.crt`) instead.

### 3. Run PostgreSQL, RabbitMQ, Redis and Mailpit with Docker
All four are managed via **Docker Compose**, which reads its values from the `.env` file.

Start the containers:
```bash
docker-compose up -d
```
The RabbitMQ management page is at <http://localhost:15672> (user and password `guest`, unless changed in `.env`).
The e-mails the API sends (password reset codes) arrive at **Mailpit**, a fake mail server: read them at
<http://localhost:8025>. Nothing leaves the machine. Only through STARTTLS: the API checks Mailpit's certificate
against `mailpit/tls/ca.crt` (`spring.mail.ssl.bundle`), and refuses to send to a server without TLS
(`mail.smtp.starttls.required`).

---

## ▶️ Run the application

```bash
./gradlew bootRun
```

Or using IntelliJ, just run the `BrazilbankApplication` class.

### Or run everything with Docker
The `Dockerfile` builds an image of the API, and the `app` profile of Docker Compose starts it together with PostgreSQL
and RabbitMQ (same `.env` file, same port):
```bash
docker-compose --profile app up -d --build
```
The API waits until the database and RabbitMQ are ready before starting. To see its logs:
`docker logs -f brazilbank-app`. Stop `./gradlew bootRun` first if it is running, since both use the same port.

About the image:
- **Two stages:** one with the JDK compiles the code; the final image has only the JRE and the jar.
- **Layers:** libraries and our code are copied separately, so a code change rebuilds only the small last layer.
- **No root:** the application runs as an unprivileged user.
- **No secrets inside:** `JWT_SECRET` and the passwords come from environment variables when the container starts.
- **Health check:** Docker asks the API whether it is ready; `docker ps` shows `healthy` or `unhealthy`.

### Health and metrics
Spring Boot Actuator answers on a separate port (`8081`, `MANAGEMENT_PORT` in `.env`), meant for monitoring tools in
the internal network. It must never be published to the internet; the public port (`8080`) does not have these routes.
It only answers through TLS (`https://`), with the certificate of `management/tls/generate-certs.sh`: clients check
it against `management/tls/ca.crt` (`curl --cacert`), so the operators' passwords never cross the network in plain
text, nor reach whoever pretends to be this port.

| Endpoint | What it says |
|---|---|
| `GET /actuator/health` | Status of each part (`db`, `rabbit`, disk), without details |
| `GET /actuator/health/liveness` | The process is alive. Depends on nothing external, so a database outage does not restart the API |
| `GET /actuator/health/readiness` | The API can serve requests: depends on the database, but not on RabbitMQ (events wait in the outbox) nor on Redis (reads go to the database) |
| `GET /actuator/prometheus` | Metrics in the Prometheus format: requests, response times, database connections, memory |
| `POST /actuator/jobs/{name}` | Starts a job by hand: `savingsYieldJob` (body `{"date": "2026-12-10"}`, default yesterday) or `cleanupJob` (default today). Operators only. See below |
| `GET /actuator/jobs/{name}/{executionId}` | How a run started by hand is now: running, completed or failed. Operators only |

Endpoints that would reveal secrets or memory contents (`env`, `heapdump`, `configprops`...) are not exposed.

The schedulers pay the savings yield of the last 7 days and clean up every night. For anything else (a yield day
older than that, a cleanup after a missed night), run the job by hand, with your operator account (HTTP Basic, the name and password of your line in
`operators.htpasswd`). The log of each run says who asked for it (`operator=maria`):
```bash
# -u maria alone makes curl ask for the password, which then stays out of the shell history
curl --cacert management/tls/ca.crt -u maria -X POST https://localhost:8081/actuator/jobs/savingsYieldJob \
  -H 'Content-Type: application/json' -d '{"date": "2026-12-10"}'
# 202 {"job":"savingsYieldJob","date":"2026-12-10","execution_id":31,"status":"STARTING"}

curl --cacert management/tls/ca.crt -u maria https://localhost:8081/actuator/jobs/savingsYieldJob/31
# {"job":"savingsYieldJob","date":"2026-12-10","execution_id":31,"status":"COMPLETED",
#  "started_at":"2026-12-21T09:15:02.123","ended_at":"2026-12-21T09:15:04.876"}
```
The answer does not wait for the job, which may take longer than any HTTP client waits: `202` with the `execution_id`
of the run, followed with `GET` until the status is `COMPLETED` or `FAILED` (see the logs; running the same day again
continues from where it stopped). When no run is created: `200` the day already finished before (a day is never paid
twice), `409` it is running in another instance, `400` for a day that has not ended yet, and `401` without the
operator password. Two locks protect it: port `8081` stays in the internal network, and running or following a job
requires the operator. Health and metrics stay open, for the monitoring tools; they change nothing. Each wrong
operator password is logged (`Operator login failed`, with the operator, only when the name exists, and the address)
and counted (`brazilbank_operator_login_failures_total`); more than 5 in 10 minutes fire the `OperatorLoginFailures`
alert.

If the process dies in the middle of a job (`kill -9`, machine turned off), Spring Batch would keep the run as
`STARTED` forever and refuse that day. A recovery task marks as failed any run with nothing written for 10 minutes,
and the next attempt continues from the last committed chunk. A run that is still working writes at every chunk, so
it is never touched.

### Dashboards and alerts (Prometheus + Grafana + Alertmanager)
```bash
docker-compose --profile monitoring up -d                 # with the API running via ./gradlew bootRun
docker-compose --profile app --profile monitoring up -d   # or everything in containers
```
- **Grafana** at <http://localhost:3000>: the *Brazil Bank* dashboard opens without login (to edit, user `admin`,
  password `GRAFANA_PASSWORD` from `.env`). It shows whether the API is up, requests per second, response time
  (95th percentile), transfers per minute, errors, database connections, memory, the outbox, the DLQ, the two
  jobs (savings yield days owed, days since the last cleanup) and the share of customer reads answered by the cache.
- **Prometheus** at <http://localhost:9090>: collects the metrics every 15 seconds and checks the alerts at
  [/alerts](http://localhost:9090/alerts).
- **Alertmanager** at <http://localhost:9093>: receives the firing alerts and sends them by e-mail and to Slack.
  Alerts with the same name go in one message, and a new one says when the problem is gone. Silences (e.g. during a
  maintenance) are created on this page.
- **Mailpit** at <http://localhost:8025>: the fake mail server, which also keeps the alert e-mails, so nothing leaves
  the machine. Like a real one, it requires a login. With no API running, `ApiDown` arrives there in about 2 minutes.
- **A fake Slack**: logs each message, with the webhook (one per channel) and the text people would read
  (`docker logs -f brazilbank-slack`).

| Alert | Fires when |
|---|---|
| `ApiDown` | Prometheus cannot reach the API for 1 minute |
| `DeadLetterQueueNotEmpty` | A message failed every attempt and is waiting in a DLQ |
| `OutboxStalled` | An event has been waiting over 60 s to be sent (usually RabbitMQ is down) |
| `HighServerErrorRate` | More than 5% of the requests fail with `5xx` for 5 minutes |
| `ManyLoginLockouts` | More than 20 logins refused for locked e-mails in 5 minutes (someone may be guessing passwords) |
| `SavingsYieldLate` | The savings yield of a past day is still not paid 2 hours later (the job keeps failing or is not running) |
| `CleanupLate` | The nightly cleanup job missed a night (failed or the API was not running at 03:15) |
| `CacheUnavailable` | Redis keeps failing for 5 minutes: the cache is off and the customers are read from the database |
| `Watchdog` | Always, on purpose: see below |

The `severity` label decides who is told and how often (`monitoring/alertmanager/alertmanager.yml`):

| Severity | Receiver | Repeats while firing |
|---|---|---|
| `critical` | `on-call@brazilbank.local` and `#brazilbank-on-call` on Slack (someone must act now) | Every hour |
| `warning` | `team@brazilbank.local` and `#brazilbank-alerts` on Slack (look at it today) | Every 12 hours |

**Who watches the watchers?** If Prometheus or Alertmanager stop, no alert fires, and the silence looks like
"everything is fine". So the `Watchdog` alert fires all the time and goes, every minute, to a *dead man's switch*: an
outside service that warns someone when the signal **stops** arriving. It never becomes an e-mail. Locally, a fake
switch only logs each signal (`docker logs -f brazilbank-dead-mans-switch`). In production, put the secret ping URL
of a real service (e.g. Healthchecks.io, period 1 minute, grace 5 minutes) in
`monitoring/alertmanager/dead-mans-switch-url`. Measured: when Prometheus stops, the signals keep coming for about
3 minutes (until the last alert it sent expires), so the warning would arrive about 10 minutes after the failure.

**In production**, the routes stay; only the destinations change. The secrets are files next to
`alertmanager.yml`, never in the YAML. Locally, they point at the fakes; in production, they come from a secret store
(e.g. a Kubernetes secret mounted in the same folder), not from Git:

| File | Locally | In production |
|---|---|---|
| `smtp-password` | The fake password Mailpit expects | The password of the real mail server. Also set `smtp_smarthost` (and `smtp_auth_username`) to that server. TLS is already required (`smtp_require_tls: true`); a server with a certificate of a public authority does not need `smtp_tls_config.ca_file` |
| `slack-on-call-url`, `slack-alerts-url` | The fake Slack | One Slack incoming webhook URL per channel (a webhook posts only in the channel it was created for; whoever has the URL posts there) |
| `dead-mans-switch-url` | The fake switch | The secret ping URL of the real service |

All of them are bound to `127.0.0.1`, so only this machine reaches them. The DLQ size comes from RabbitMQ itself
(its Prometheus plugin), without any code in the API. The CI checks the Prometheus and Alertmanager files
(`promtool`, `amtool`), the routing of each severity and of the `Watchdog`, the alert rules against fake metric
values (`monitoring/prometheus/alerts-test.yml`) and the collector configuration, by starting it
(`monitoring/otel-collector/check-config.sh`).

### Logs
Every request gets an id, returned in the `X-Request-Id` header and written in every log line of that request.
If the caller sends its own `X-Request-Id` (letters, digits, `.`, `_`, `-`, up to 64 characters), it is kept.
Each request also writes one access line, without the query string or the body:
```
2025-09-30 10:15:02.331  INFO [3e33de35-...] b.c.a.b.a.i.logging.RequestIdFilter : method=POST path=/transfers status=201 duration_ms=22
```
The format is chosen by `LOG_FORMAT`: `text` (default, as above) or `json`, used by the Docker image. In JSON each
value is a field of its own, so log tools can filter by `request_id`, `status` or `level` without parsing text:
```json
{"@timestamp":"2025-09-30T10:15:02.331Z","level":"INFO","message":"method=POST path=/transfers status=201 duration_ms=22","request_id":"3e33de35-...","method":"POST","path":"/transfers","status":201,"duration_ms":22,"application":"brazilbank"}
```
In the container, every line is JSON from the first one: even the JVM, the OpenTelemetry agent and Logback stay quiet
unless something is wrong (see the `Dockerfile`). Each format has its own file in `src/main/resources/logging/`.
The notification consumer has no HTTP request: its lines carry the `transfer_id` instead. Every line also carries
the `trace_id` (see below), the same in the request and in the consumer that handles its event.

### Tracing (OpenTelemetry + Jaeger)
A trace shows everything one operation did, step by step, with the time of each: the HTTP request, every query, the
message sent to RabbitMQ and what the consumer did with it. It answers "why was this transfer slow?" and "where did
it fail?", which metrics (averages) and logs (loose lines) cannot.

The traces are recorded by the [OpenTelemetry Java agent](https://opentelemetry.io/docs/zero-code/java/agent/),
attached to the JVM (`-javaagent`) by `./gradlew bootRun` and by the Docker image: HTTP, JDBC, JPA and RabbitMQ are
traced without any code in the application. Sending them is off by default; to see them in Jaeger:
```bash
docker-compose --profile monitoring up -d       # Jaeger at http://localhost:16686 (and in Grafana: Explore > Jaeger)
OTEL_TRACES_EXPORTER=otlp ./gradlew bootRun      # PowerShell: $env:OTEL_TRACES_EXPORTER="otlp"; .\gradlew.bat bootRun
```
With `--profile app`, set `OTEL_TRACES_EXPORTER=otlp` in `.env`. A transfer then shows as a single trace:
```
POST /transfers                              0 ms
  SELECT ... FOR UPDATE, INSERT transfers, INSERT outbox_events
outbox transfer.completed               4 641 ms   ← the event waited ~4.5 s in the outbox
  brazilbank.events publish
    transfer.completed process                     ← the consumer, in another thread
      INSERT notifications
```
The agent alone would show two unrelated traces: it cannot know that a row written in `outbox_events` is sent later,
by the scheduler. So the event keeps the `traceparent` of the request that recorded it, and the sending continues
that trace (`OutboxTracing`).

The traces go first to an [OpenTelemetry Collector](https://opentelemetry.io/docs/collector/), which decides which
ones Jaeger keeps once each trace ends (*tail sampling*, rules in `monitoring/otel-collector/otel-collector.yml`):

| Kept | Why |
|---|---|
| Every trace with an error | A failure is what someone will look for. A scheduler that catches a failure to try again later still marks its span as an error |
| Every slow trace (over 1 s, `TRACES_SLOW_MS`) | The question "why was this slow?" needs the trace |
| A share of the others (`TRACES_SAMPLE_PERCENTAGE`, 100% locally) | In production, e.g. 10%: enough to see how things usually go, at a tenth of the storage |
| Never: the outbox polling and database calls with no operation around them | Every 5 s the outbox scheduler looks for events, and each start runs hundreds of statements (Flyway, connection pool). Before the collector, they were almost all of the traces |

### API documentation
With the application running, open <http://localhost:8080/swagger-ui.html> to read and try every endpoint in the browser.
The OpenAPI specification is at `/v3/api-docs`.

Most endpoints require a token. To try them there: create a customer, log in, copy the `access_token` from the response,
click **Authorize** and paste it.

---

## 🧪 Tests

| Command | What runs | Docker |
|---|---|---|
| `./gradlew test` | Unit and web tests | Not needed |
| `./gradlew integrationTest` | The whole application against real PostgreSQL, RabbitMQ and Redis | Required |
| `./gradlew build` | Everything, as in CI | Required |

Integration tests use [Testcontainers](https://testcontainers.com): they start disposable containers and never touch
your development environment. They cover what mocks cannot prove, such as simultaneous transfers, database constraints and
migrations over existing data.

### Dependencies and known vulnerabilities

Every library version, including the ones that come with others, is fixed in `gradle.lockfile`. The CI looks each one
up in the [OSV](https://osv.dev) database of known vulnerabilities on every push and once a week, and fails on any
vulnerability not listed in `osv-scanner.toml`, where each accepted one has its reason.

After adding or upgrading a dependency, update the lock file (the build fails while it is out of date):

```bash
./gradlew dependencies --write-locks
```

---

## 📨 Transfer notifications

The customer gets the transfer response right away; both sides are notified afterwards, in the background.

```
POST /transfers ──► transfer + event saved in the same database transaction (outbox_events)
                        │
                        ▼  scheduler, every 5 seconds
                    RabbitMQ: exchange brazilbank.events ──► queue notification.transfer-completed
                                                                  │
                                                                  ▼  consumer
                                                              notifications table
```

- **No event is lost:** if RabbitMQ is down, transfers keep working and the events wait in the database.
- **No one is notified twice:** a message may be delivered more than once, and the consumer ignores repetitions.
- **Bad messages do not block the queue:** after 3 attempts they go to `notification.transfer-completed.dlq`.
- **One trace from end to end:** the event carries the trace of the request, so the transfer and its notification
  show together in [Jaeger](#tracing-opentelemetry--jaeger).

Sending is simulated: the notification is recorded in the `notifications` table and can be read with
[`GET /customers/{id}/notifications`](#list-notifications-of-a-customer).

---

## ⚡ Cache (Redis)

A customer read by id (`GET /customers/{id}`, the password change) is kept in Redis for 10 minutes
(`cache.customers.time-to-live`), so the next reads do not go to the database:

```
findById ──► Redis has it? ── yes ──► answer
                  │ no
                  ▼
             PostgreSQL ──► copy to Redis (JSON) ──► answer
```

- **Only what can be a little old:** a customer's data rarely changes. Balances, statements and existence checks always
  come from the database: a stale balance would be a wrong answer, and a stale check would let a rule be broken.
- **The API does not need it:** if Redis stops answering, it gives up after 200 ms and reads from the database.
  Readiness does not depend on it.
- **A circuit breaker** (Resilience4j): when half of the last cache calls fail, the API stops trying Redis for 10
  seconds (`cache.circuit-breaker.open-for`) and reads straight from the database, without the 200 ms wait. Then one
  read tries Redis again: if it answers, the cache is back. The log gets one line per change, not a warning per
  request, and the `CacheUnavailable` alert fires if the cache stays off for 5 minutes
  (`brazilbank_cache_circuit_open`). An unreadable entry does not count: it is a problem of that customer, not of Redis.
- **A change replaces the copy:** saving a customer writes the new version to the cache once the database commits,
  and a read only fills an empty key (`putIfAbsent`, `SET NX` in Redis). So a read that started before the change
  and finishes after it cannot put the old version back, the classic race of cache-aside.
- **No domain change:** the cache is a decorator of the `CustomerRepository` port (`CachingCustomerRepository`);
  the use cases do not know it exists.
- **Ended sessions too:** every request with an access token asks whether its session was ended. The answer is kept in
  Redis for 1 minute (`cache.session-revocations.time-to-live`, `CachingRefreshTokenRepository`), so a session costs
  at most one query a minute. Ending a session writes "ended" at once, and a missing answer (expired, dropped, or Redis
  down) comes from the database, which is the truth: Redis losing it never lets an ended session in.
- **Encrypted:** entries are JSON encrypted with AES-256-GCM (`CacheCipher`), with the key `CACHE_ENCRYPTION_KEY`,
  which never goes to Redis. `redis-cli get customers::<id>` shows only noise. GCM also authenticates: a value
  changed in Redis, or written without the key, is read as a miss. Inside the encrypted value go the id it belongs to
  and its own end of life, so whoever writes to Redis cannot copy one customer's entry into another's key (the API
  would show it to the wrong person), nor put an old "session active" back after a logout for longer than its
  1 minute. Changing the key only empties the cache: the database answers until each entry is written again.
- **Measured:** hits and misses are in `cache_gets_total`, and the time of each Redis command in `lettuce_seconds`
  (measured by the Redis client, label `db_operation`); both are in the Grafana dashboard.

Redis keeps nothing on disk (it is a copy of PostgreSQL) and, when full, drops the least recently used keys. It holds
personal data (the e-mail and CPF of the cached customers), so it is locked down (`redis/redis.conf`):

- **Only TLS:** the plain text port is off. The API checks that the certificate of Redis was signed by the authority in
  `REDIS_CA_CERT` and is valid for the name it connected to, so an impostor Redis does not get the password.
- **Only the API's user:** the default user, which can do everything, is off. The API logs in as `brazilbank`
  (`REDIS_PASSWORD`), which reaches only the keys of the caches (`customers::*`, `session-revocations::*`) and of the
  rate limit (`rate-limit::*`), and only the commands they use. A leaked password reads the cache (only encrypted values), but cannot run `FLUSHALL`,
  `KEYS` or `CONFIG`: Redis answers `NOPERM` (`RedisAccessIntegrationTest`).
- **The password never goes in an argument**, which anyone on the machine would see with `ps`: `redis/start.sh` adds
  it to the user's line and gives the configuration to Redis through standard input. With `redis-cli`, it goes in the
  `REDISCLI_AUTH` variable (already set in the container).
- **Not root** inside the container (`user: redis`).

With the values encrypted, the password of Redis, a copy of its memory or of its traffic reads nothing of the
customers. The certificates are local ones, made by a script; in production they come from the company's authority or
the cloud provider, renewed by themselves (see the technical debts).

---

## 🗓 Batch jobs (Spring Batch)

### Savings yield

Every open savings account earns a yield for each day, about 0.5% a month (`savings.yield.daily-rate`).
The `savingsYieldJob` pays it after the day ends:

```
scheduler, every hour ──► which days are still owed? (up to yesterday, at most 7 days back)
                               │  one run per day, oldest first
                               ▼
                      reader: ids of open savings accounts, 100 at a time ("after id X")
                               │
                               ▼  one database transaction per chunk of 100
                      writer: for each account, lock it and record a YIELD transaction
```

- **On the balance at the end of the day:** a deposit made this morning, before the job ran, does not earn for
  yesterday. A yield paid late counts for the day it refers to, so the next day earns on it.
- **Fractions of a cent are dropped:** `1000.00` earns `0.16` a day; `10.00` earns nothing.
- **Never paid twice:** a day is a job parameter, so Spring Batch refuses to run a finished day again; and each account
  accepts one yield per day (checked after the lock and guaranteed by `UNIQUE (account_id, yield_date)`).
- **Restarts from where it stopped:** each chunk commits the yields together with the reader's position. If the job fails
  at account 150 000, the next run (one hour later) continues from the last committed chunk.
- **No day is skipped:** when a day fails, the following days wait for it. Days missed while the API was down are paid
  on the next run.
- The yield appears in the [statement](#account-statement) as a `YIELD` transaction, with the day it refers to in
  `yield_date`. The run history (status, accounts read, duration) is kept in the `batch_*` tables.

### Cleanup

Every day at 03:15 the `cleanupJob` deletes what is no longer needed, so no table grows forever:

| Table | What is deleted |
|---|---|
| `outbox_events` | Events sent more than 7 days ago (pending events are never deleted) |
| `login_attempts` | Rows neither locked nor counting recent failures (they change nothing) |
| `refresh_tokens` | Tokens of sessions that ended (7 days after the login) |
| `trusted_devices` | Devices not used to log in for 90 days |
| `password_resets` | Codes that expired (15 minutes after they were sent) |
| `batch_*` | Job runs finished more than 90 days ago |

Rows are deleted 1000 at a time, each batch in its own short transaction, so the tables stay available while it runs.

---

## 📌 Example Endpoints

Only [creating a customer](#create-a-customer) and [logging in](#log-in) are public. Every other request must send the
token returned by the login:
```http
GET /accounts
Authorization: Bearer eyJhbGciOiJIUzI1NiJ9...
```
Without a valid token, the answer is `401`:
```json
{
  "timestamp": "2025-09-30T04:07:05.123Z",
  "status": 401,
  "message": "Missing, invalid or expired access token",
  "errors": []
}
```
Each customer only reaches their own data. The account, transfer, session or customer of someone else answers `404`,
exactly as if it did not exist, so nobody can find out which ones do.

A method the route does not accept (e.g. `PUT /accounts`) answers `405`, with the accepted ones in the `Allow` header,
and a body that is not JSON answers `415`. An unexpected error answers `500` with a generic message: the details go to
the application log, never to the response.

To keep the examples below short, they leave out the `Authorization` header and the `401` error.

### Create a customer
```http
POST /customers
Content-Type: application/json

{
  "name": "João Pereira",
  "email": "joao.pereira@example.com",
  "document": "12345678909",
  "phone": "11900000000",
  "birth_date": "1985-03-10",
  "password": "my-password-123"
}
```
`email` is case-insensitive and stored in lower case: `Joao@Example.com` and `joao@example.com` are the same e-mail.

`document` is a CPF, with or without punctuation, and is stored as digits only.

`password` must have at least 8 characters and at most 72 bytes. Only its hash (BCrypt) is stored, and no response ever includes it.

**Errors**
| Status | When |
|---|---|
| `400` | A required field is missing or blank |
| `422` | `email` is invalid or already registered, `document` is not a valid CPF or is already registered, `birth_date` is in the future, or `password` is too short or too long |
| `429` | More than 10 customers created from the same address in an hour. The `Retry-After` header says how many seconds are left |

### Log in
```http
POST /auth/login
Content-Type: application/json

{
  "email": "joao.pereira@example.com",
  "password": "my-password-123",
  "device_token": "Zp4Lw7Rk..."
}
```
`device_token` is optional: the one a previous login gave this device.

**Response Example** (`200 OK`)
```json
{
  "access_token": "eyJhbGciOiJIUzI1NiJ9...",
  "token_type": "Bearer",
  "expires_in": 900,
  "refresh_token": "hX3k9Qm2...",
  "device_token": "Zp4Lw7Rk..."
}
```
The access token identifies the customer and expires in 15 minutes. Before or after that, the client gets a new one
with the refresh token (`POST /auth/refresh`), without asking for the password again. A login lasts 7 days: then the
refresh token stops working, and the customer logs in again. Keep the refresh token as safe as a password.

The access token belongs to the session of this login (its `sid` claim). When the session ends (logout, password
change or reset, a reused refresh token), the access tokens of the session are refused at once, with `401`, though
they have not expired.

`device_token` comes only in a login that did not send one: the device keeps it and sends it with the next logins.
Anyone who knows an e-mail can lock it with 5 wrong passwords, but a login with the device token of that customer
counts its failures on the device, not on the e-mail: the customer still gets in from the devices they use, and the
device is locked only by its own 5 failures. The token stays valid for 90 days after the last login with it, and
stops working when the password changes or is reset.

**Errors**
| Status | When |
|---|---|
| `400` | `email` or `password` missing |
| `401` | Wrong e-mail or password (the answer does not tell which) |
| `422` | `email` has an invalid format |
| `429` | 5 failures with this e-mail in 15 minutes (or from this device, with its `device_token`): it is locked for 15 minutes, even for the right password. The `Retry-After` header says how many seconds are left. Unknown e-mails are locked the same way, so the lock reveals nothing. Also: more than 30 logins from the same address (IPv6: the same /64 network) in 15 minutes, whatever the e-mails. Refused before checking anything, so it does not count as a failure of the e-mail |

### Renew the access token
Exchanges the refresh token for a new access token and a new refresh token. Public: the refresh token is the proof.
```http
POST /auth/refresh
Content-Type: application/json

{
  "refresh_token": "hX3k9Qm2..."
}
```
**Response:** `200 OK`, the same body as the login, with a **new** `refresh_token`.

Each refresh token works once (rotation): keep the new one. Using one a second time means two clients have it, one
of them probably a thief, so the whole session ends and every device of that login has to log in again. The session
does not get longer with each refresh: it ends 7 days after the login.

**Errors**
| Status | When |
|---|---|
| `400` | `refresh_token` missing |
| `401` | Unknown, already used, revoked (logout or password change) or expired. The answer is the same for all of them: log in again |

### Log out
Ends the session of the refresh token, on this device only.
```http
POST /auth/logout
Content-Type: application/json

{
  "refresh_token": "hX3k9Qm2..."
}
```
**Response:** `204 No Content`, also for a token that is unknown or already ended (the answer reveals nothing).
It does not need the access token, which may have expired. The access tokens of the session stop working too, at
once.

### List your sessions
Where you are logged in: one session per login that has not ended (logout, password change, or 7 days), last used
first. Each one is named by the `User-Agent` header of its login, cut to 200 characters (`null` if the device did not
send one). The session of this request has `current` true.
```http
GET /auth/sessions?page=0&size=20
```
| Parameter | Default | Rule |
|---|---|---|
| `page` | `0` | Zero or greater |
| `size` | `20` | Between 1 and 100 (`400` otherwise) |

**Response Example** (`200 OK`)
```json
{
  "content": [
    {
      "id": "7f1c2a9e-3b4d-4e5f-8a6b-9c0d1e2f3a4b",
      "device": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) Firefox/146.0",
      "started_at": "2026-12-27 09:30:00",
      "last_used_at": "2026-12-27 11:45:00",
      "expires_at": "2027-01-03 09:30:00",
      "current": true
    },
    {
      "id": "2b8e4d6f-1a3c-4e5f-9b7d-0c2e4f6a8b1d",
      "device": "Mozilla/5.0 (iPhone; CPU iPhone OS 18_2 like Mac OS X)",
      "started_at": "2026-12-25 20:10:00",
      "last_used_at": "2026-12-26 08:00:00",
      "expires_at": "2027-01-01 20:10:00",
      "current": false
    }
  ],
  "page": 0,
  "size": 20,
  "total_elements": 2,
  "total_pages": 1
}
```
`last_used_at` is the last time the session got tokens: the login, or the last renewal (every 15 minutes while the
device is in use).

### End a session
Logs out another device (a lost phone, say), without its refresh token. Its refresh token and its access tokens stop
working at once.
```http
DELETE /auth/sessions/2b8e4d6f-1a3c-4e5f-9b7d-0c2e4f6a8b1d
```
**Response:** `204 No Content`

**Errors**
| Status | When |
|---|---|
| `404` | Session not found, already ended, or of someone else |

### Change password
Changes the password of the logged-in customer, who confirms the current one.
```http
PUT /auth/password
Authorization: Bearer <token>
Content-Type: application/json

{
  "current_password": "my-password-123",
  "new_password": "my-new-password-456"
}
```
**Response:** `204 No Content`.

A wrong current password counts as a failed login of the customer's e-mail: a stolen token is not enough to guess
the password without limit. The change ends every session of the customer, on every device (all refresh tokens):
they log in again with the new password, and get new device tokens. The access tokens already issued, the one of this
request included, stop working at once.

**Errors**
| Status | When |
|---|---|
| `400` | `current_password` or `new_password` missing |
| `422` | The current password is wrong, or the new one is too short, too long or the same as the current one |
| `429` | The e-mail is locked by too many failures, here or in the login. The `Retry-After` header says how many seconds are left |

### Reset a forgotten password
Two steps, without the current password nor a token. First, ask for a code:
```http
POST /auth/password-reset
Content-Type: application/json

{
  "email": "joao.pereira@example.com"
}
```
**Response:** `202 Accepted`, the same whether the e-mail belongs to a customer or not (the answer reveals nothing).

A customer gets an e-mail with an 8-digit code (locally, at <http://localhost:8025>), a few seconds later. It works
once, for 15 minutes from when it was sent. A new code can be asked once a minute, and replaces the previous one.
The request only records that an e-mail is due: a scheduler makes the code and sends it, and with the mail server
down the e-mail waits in the database and is tried again (with a new code) every 30 seconds, for up to 15 minutes.
The `PasswordResetEmailsLate` alert fires when one waits for more than 2 minutes. Then choose the new password with it:
```http
POST /auth/password-reset/confirm
Content-Type: application/json

{
  "email": "joao.pereira@example.com",
  "code": "04817263",
  "new_password": "my-new-password-456"
}
```
**Response:** `204 No Content`.

After 5 wrong codes, the code stops working, even the right one: ask for a new one. The reset ends every session of
the customer and forgets their device tokens, as a password change does, and unlocks the e-mail if someone locked it guessing passwords. It also
works for customers registered before passwords existed: it creates their password.

**Errors**
| Status | When |
|---|---|
| `400` | `email`, `code` or `new_password` missing |
| `422` | The e-mail has an invalid format; the code is wrong, expired, already used or was tried too many times (the answer does not tell which, nor whether the e-mail belongs to a customer); or the new password is too short or too long |
| `429` | More than 20 requests and codes from the same address in 15 minutes. The `Retry-After` header says how many seconds are left |

### Find customer by Id
Only your own data: the `id` must be the one of the logged-in customer (`404` otherwise).
```http
GET /customers/5bfcd89e-d567-409c-a5b1-48bc912d42aa
```
**Response Example**
```json
{
    "id": "5bfcd89e-d567-409c-a5b1-48bc912d42aa",
    "name": "João Pereira",
    "email": "joao.pereira@example.com",
    "document": "12345678909",
    "phone": "11900000000",
    "birth_date": "1985-03-10", 
    "created_at": "2025-09-30 01:07:05",
    "updated_at": null,
    "deleted_at": null
}
```

### List notifications of a customer
Newest first, paged by cursor like the [statement](#account-statement): send the `next_cursor` of the response back
as `cursor` to get the next page (`size` between 1 and 100, default 20). Notifications are created in the background,
so they may take a few seconds to appear after a transfer.
```http
GET /customers/5bfcd89e-d567-409c-a5b1-48bc912d42aa/notifications?size=20
```
**Response Example** (`200 OK`)
```json
{
  "content": [
    {
      "id": "0d2f1c3b-7a64-4c1e-8f0e-6b1d2a9c5e77",
      "customer_id": "5bfcd89e-d567-409c-a5b1-48bc912d42aa",
      "type": "TRANSFER_RECEIVED",
      "message": "You received R$ 25.00 from account 0000000001-8",
      "transfer_id": "699a4d04-dfee-431e-9f0a-f070fa04e2fe",
      "created_at": "2025-09-30 01:07:08"
    }
  ],
  "size": 20,
  "next_cursor": null
}
```
**Errors**
| Status | When |
|---|---|
| `400` | `size` out of range or not a number, or a `cursor` that was changed |
| `404` | The `id` is not the one of the logged-in customer |

### Create an account
```http
POST /accounts
Content-Type: application/json

{
  "balance": 500.00,
  "type": "CHECKING"
}
```
The account belongs to the logged-in customer.

`balance` is the initial balance: zero or more, with at most 2 decimal places (`422` otherwise).

### List your accounts
Paginated, newest first. Includes the closed ones (`deleted_at` filled in).
```http
GET /accounts?page=0&size=20
```
| Parameter | Default | Rule |
|---|---|---|
| `page` | `0` | Zero or greater |
| `size` | `20` | Between 1 and 100 (`400` otherwise) |

**Response Example** (`200 OK`)
```json
{
  "content": [
    {
      "id": "1475eb2d-2565-41a5-a289-2f03d2f6e256",
      "number": "0000000001-8",
      "balance": 20.00,
      "customer_id": "c28ecd31-189f-4b51-ab55-eadf7c85e1d8",
      "type": "CHECKING",
      "created_at": "2025-09-30 01:07:05",
      "updated_at": null,
      "deleted_at": null
    },
    {
      "id": "ac59e405-b53d-418e-ae0b-fb7a6102055f",
      "number": "0000000002-6",
      "balance": 20.00,
      "customer_id": "c28ecd31-189f-4b51-ab55-eadf7c85e1d8",
      "type": "CHECKING",
      "created_at": "2025-09-30 01:07:05",
      "updated_at": null,
      "deleted_at": null
    }
  ],
  "page": 0,
  "size": 20,
  "total_elements": 2,
  "total_pages": 1
}
```
### Close an account
Closes the account (soft delete: `deleted_at` is set and its statement stays available).
Only an account with zero balance can be closed; a closed account accepts no deposits, withdrawals or transfers.
Closed accounts do not count toward the limit of 3 open accounts per customer.
```http
DELETE /accounts/1475eb2d-2565-41a5-a289-2f03d2f6e256
```
**Response:** `204 No Content`

**Errors**
| Status | When |
|---|---|
| `404` | Account not found |
| `422` | The account still has balance, or is already closed |

### Deposit into an account
Adds money to the account balance and records a `DEPOSIT` transaction (both in a single database transaction).
The account is locked while the operation runs, so simultaneous operations on the same account wait for their turn instead of failing.

The `Idempotency-Key` header is required and works as in [transfers](#transfer-between-accounts): repeating a request
with the same key returns the original transaction, without depositing again.
```http
POST /accounts/1475eb2d-2565-41a5-a289-2f03d2f6e256/deposits
Content-Type: application/json
Idempotency-Key: 5f0c2a52-8a52-4f0e-a3b4-6f2b7c9d1e10

{
  "amount": 50.00
}
```
**Response Example** (`201 Created`, with header `Location: /accounts/{id}/transactions/{transactionId}`)
```json
{
  "id": "93140392-1449-4afe-9be9-ac708ee13795",
  "account_id": "1475eb2d-2565-41a5-a289-2f03d2f6e256",
  "type": "DEPOSIT",
  "amount": 50.00,
  "balance_after": 70.00,
  "created_at": "2025-09-30 01:07:05",
  "transfer_id": null,
  "yield_date": null
}
```
**Errors**
| Status | When |
|---|---|
| `400` | `Idempotency-Key` or `amount` missing or malformed |
| `404` | Account not found |
| `422` | `amount` is zero, negative or has more than 2 decimal places; the account is closed; or the `Idempotency-Key` was already used for a different operation on this account |

### Withdraw from an account
Takes money from the account balance and records a `WITHDRAWAL` transaction (both in a single database transaction).
The account is locked while the operation runs, so simultaneous operations on the same account wait for their turn instead of failing.
The balance can never become negative.

The `Idempotency-Key` header is required and works as in [transfers](#transfer-between-accounts): repeating a request
with the same key returns the original transaction, without withdrawing again.
```http
POST /accounts/1475eb2d-2565-41a5-a289-2f03d2f6e256/withdrawals
Content-Type: application/json
Idempotency-Key: c7e4b1d9-2f36-4b8a-9a0d-1e5f3c7a8b42

{
  "amount": 30.00
}
```
**Response Example** (`201 Created`, with header `Location: /accounts/{id}/transactions/{transactionId}`)
```json
{
  "id": "377a8210-68e6-4d6d-b5f8-c99de4a2007b",
  "account_id": "1475eb2d-2565-41a5-a289-2f03d2f6e256",
  "type": "WITHDRAWAL",
  "amount": 30.00,
  "balance_after": 40.00,
  "created_at": "2025-09-30 01:07:05",
  "transfer_id": null,
  "yield_date": null
}
```
**Errors**
| Status | When |
|---|---|
| `400` | `Idempotency-Key` or `amount` missing or malformed |
| `404` | Account not found |
| `422` | `amount` is zero, negative, has more than 2 decimal places, or is greater than the available balance; the account is closed; or the `Idempotency-Key` was already used for a different operation on this account |

### Account statement
Lists the account transactions (deposits, withdrawals, transfer legs and savings yields), newest first, one page at a time.
The first request has no `cursor`. To get the next page, send the `next_cursor` of the response back as `cursor`;
it is `null` on the last page.
```http
GET /accounts/1475eb2d-2565-41a5-a289-2f03d2f6e256/transactions?size=20
GET /accounts/1475eb2d-2565-41a5-a289-2f03d2f6e256/transactions?size=20&cursor=MjAyNS0wOS0zMFQwMTowNzowNV8zNzdhODIxMC02OGU2LTRkNmQtYjVmOC1jOTlkZTRhMjAwN2I
```
| Parameter | Default | Rule |
|---|---|---|
| `cursor` | none (first page) | The `next_cursor` of the previous page, unchanged |
| `size` | `20` | Between 1 and 100 |

Why a cursor and not a page number: "page 5000" makes the database read and throw away 100 000 rows, and the total
needs a count of the whole history on every request. The cursor says "after this transaction", and the database starts
reading right there, through the index. With one million transactions in an account, page 5000 took 18 ms plus 73 ms
of counting by page number, and 0.05 ms by cursor. And a transaction made while paging does not make the next page
repeat a row. The price: there is no total and no jumping to page N, which a statement does not need.

**Response Example** (`200 OK`)
```json
{
  "content": [
    {
      "id": "5d6b1c0e-7a2f-4e8b-9c3d-0f1e2a3b4c5d",
      "account_id": "1475eb2d-2565-41a5-a289-2f03d2f6e256",
      "type": "YIELD",
      "amount": 0.01,
      "balance_after": 100.01,
      "created_at": "2025-10-01 00:05:03",
      "transfer_id": null,
      "yield_date": "2025-09-30"
    },
    {
      "id": "aa1d2a5e-6c3e-4f0b-9f57-2f3e0c4c1d10",
      "account_id": "1475eb2d-2565-41a5-a289-2f03d2f6e256",
      "type": "TRANSFER_OUT",
      "amount": 30.00,
      "balance_after": 100.00,
      "created_at": "2025-09-30 01:09:12",
      "transfer_id": "699a4d04-dfee-431e-9f0a-f070fa04e2fe",
      "yield_date": null
    },
    {
      "id": "377a8210-68e6-4d6d-b5f8-c99de4a2007b",
      "account_id": "1475eb2d-2565-41a5-a289-2f03d2f6e256",
      "type": "DEPOSIT",
      "amount": 50.00,
      "balance_after": 130.00,
      "created_at": "2025-09-30 01:07:05",
      "transfer_id": null,
      "yield_date": null
    }
  ],
  "size": 20,
  "next_cursor": null
}
```
**Errors**
| Status | When |
|---|---|
| `400` | `size` out of range or not a number, or a `cursor` that was changed |
| `404` | Account not found |

### Find a transaction of an account
```http
GET /accounts/1475eb2d-2565-41a5-a289-2f03d2f6e256/transactions/377a8210-68e6-4d6d-b5f8-c99de4a2007b
```
Returns the transaction in the same format as the statement items (`200 OK`).
A transaction that exists but belongs to another account is reported as `404`.

### Transfer between accounts
Moves money from one of your accounts to any other in a single database transaction: debits the source, credits the target
and records a `TRANSFER_OUT` transaction on the source and a `TRANSFER_IN` on the target, both linked by `transfer_id`.
Both accounts are locked while the transfer runs, so simultaneous transfers on the same account wait for their turn instead of failing.

The `Idempotency-Key` header is required: a UUID generated by the client for each transfer it wants to make.
If the response is lost (e.g. network failure), send the same request again with the same key: the original transfer
is returned and the money is not moved twice. A rejected transfer does not use up its key.
```http
POST /transfers
Content-Type: application/json
Idempotency-Key: 0b9f6c1e-5d0a-4c39-9d5e-3f1f5a8b7c21

{
  "source_account_id": "1475eb2d-2565-41a5-a289-2f03d2f6e256",
  "target_account_id": "3355d111-f293-457a-b2f2-28d8aaa0e8cd",
  "amount": 25.00
}
```
**Response Example** (`201 Created`, with header `Location: /transfers/{id}`)
```json
{
  "id": "699a4d04-dfee-431e-9f0a-f070fa04e2fe",
  "source_account_id": "1475eb2d-2565-41a5-a289-2f03d2f6e256",
  "target_account_id": "3355d111-f293-457a-b2f2-28d8aaa0e8cd",
  "amount": 25.00,
  "created_at": "2025-09-30 01:07:05"
}
```
**Errors**
| Status | When |
|---|---|
| `400` | `Idempotency-Key`, `source_account_id`, `target_account_id` or `amount` missing or malformed |
| `404` | The source is not one of your accounts, or the target does not exist |
| `422` | Same source and target account; `amount` zero, negative or with more than 2 decimal places; not enough balance in the source; one of the accounts is closed; or the `Idempotency-Key` was already used for a different transfer |

---

### Find a transfer
```http
GET /transfers/699a4d04-dfee-431e-9f0a-f070fa04e2fe
```
Returns the transfer in the same format as the creation response (`200 OK`). Both who sent and who received the money can
see it; to anyone else, the answer is `404`.

---

## 🧑‍💻 Autor
Desenvolvido por **Anderson Souza** – Desenvolvedor de Software Sênior  
[LinkedIn: Anderson de Souza](https://www.linkedin.com/in/anderson-de-souza-9a6a2339/)
 
