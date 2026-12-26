# Image of the Brazil Bank API, built in two stages:
#   1. build: has the JDK and Gradle, compiles the code and produces the jar.
#   2. runtime: has only the JRE and the application. Compilers and source code stay out of the final image.
#
#   docker build -t brazilbank .
#
# The tests are not run here: the CI runs them on every push, with Docker available for the Testcontainers.

FROM eclipse-temurin:25-jdk-noble AS build
WORKDIR /workspace

# Dependencies first: this layer is reused while build.gradle does not change, so editing the code
# does not download everything again.
COPY gradlew settings.gradle build.gradle gradle.lockfile ./
COPY gradle gradle
RUN chmod +x gradlew && ./gradlew --no-daemon dependencies > /dev/null

COPY src src
RUN ./gradlew --no-daemon bootJar copyOtelAgent

# Splits the jar into layers, from the one that changes least (libraries) to the one that changes most (our code).
# --launcher keeps Spring Boot's launcher, started below (jarmode=layertools until Spring Boot 3.2).
RUN java -Djarmode=tools -jar build/libs/*.jar extract --layers --launcher --destination extracted


FROM eclipse-temurin:25-jre-noble AS runtime

# The application does not need to be root: if someone takes control of it, they get a user without privileges.
RUN groupadd --system brazilbank && useradd --system --gid brazilbank --no-create-home brazilbank

WORKDIR /app
# The OpenTelemetry agent: attached to the JVM below, it traces HTTP, JDBC and RabbitMQ without code in the application.
COPY --from=build /workspace/build/otel/opentelemetry-javaagent.jar ./
COPY --from=build /workspace/extracted/dependencies/ ./
COPY --from=build /workspace/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/extracted/application/ ./

# Logs in JSON, one object per line. The banner and the SQL of show-sql would break that format:
# they are printed straight to the console, skipping the logger.
ENV LOG_FORMAT=json \
    SPRING_MAIN_BANNER_MODE=off \
    SPRING_JPA_SHOW_SQL=false

# Tracing. The agent always runs (the trace_id goes into the logs), but sends traces only when told where:
#   OTEL_TRACES_EXPORTER=otlp and OTEL_EXPORTER_OTLP_ENDPOINT=http://<collector>:4318
# Without a collector listening, it would log an error every few seconds. Metrics stay with Prometheus (Micrometer).
ENV OTEL_SERVICE_NAME=brazilbank \
    OTEL_TRACES_EXPORTER=none \
    OTEL_METRICS_EXPORTER=none \
    OTEL_LOGS_EXPORTER=none

USER brazilbank
# 8080: the API. 8081: health and metrics, only for the internal network (never publish it to the internet).
EXPOSE 8080 8081

# Docker asks the API itself whether it is ready (database reachable), not just whether the process exists.
# start-period: time to run the migrations and start, during which failures do not count. The OpenTelemetry agent
# adds about half a minute to the start, while it prepares the classes it traces.
# The management port only answers through TLS: curl checks its certificate against the authority docker-compose mounts
HEALTHCHECK --interval=10s --timeout=3s --start-period=90s --retries=3 \
    CMD curl -fsS --cacert "${MANAGEMENT_TLS_CA:-/etc/brazilbank/management-ca.crt}" \
        "https://localhost:${MANAGEMENT_PORT:-8081}/actuator/health/readiness" > /dev/null || exit 1

# Secrets (JWT_SECRET, DB_PASSWORD...) come from environment variables when the container starts, never from the image.
# MaxRAMPercentage: the heap follows the memory limit of the container, not the memory of the machine.
# Every line written before the application configures its logs is plain text, not JSON. Two options keep them out:
#   -Xshare:off: the agent adds classes to the boot class path, so the JVM can only share part of its class cache
#     (CDS) and says so in a warning. Without CDS there is no warning; the cost measured was about 1 s of a 21 s start.
#   simpleLogger.defaultLogLevel=warn: the agent prints its version at INFO; its warnings and errors still appear.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-Xshare:off", \
            "-Dio.opentelemetry.javaagent.slf4j.simpleLogger.defaultLogLevel=warn", \
            "-javaagent:/app/opentelemetry-javaagent.jar", \
            "org.springframework.boot.loader.launch.JarLauncher"]
