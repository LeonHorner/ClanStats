# syntax=docker/dockerfile:1
# Runtime image of the backend. The jar is built before the image (./gradlew bootJar), because
# generating the jOOQ classes needs Docker. Spring Boot's layers keep rarely changing dependencies
# in their own image layers, so a new version usually only adds the application layer.
ARG JRE_IMAGE=eclipse-temurin:25-jre-alpine@sha256:69c2a26e9894016e274c880fa542956d005b3755f84db765145185e87405bd89

FROM ${JRE_IMAGE} AS extract
WORKDIR /build
COPY build/libs/clanstats-backend.jar app.jar
RUN java -Djarmode=tools -jar app.jar extract --layers --launcher --destination extracted

FROM ${JRE_IMAGE}
RUN addgroup -S -g 10001 clanstats && adduser -S -D -H -u 10001 -G clanstats clanstats
WORKDIR /app
COPY --from=extract /build/extracted/dependencies/ ./
COPY --from=extract /build/extracted/spring-boot-loader/ ./
COPY --from=extract /build/extracted/snapshot-dependencies/ ./
COPY --from=extract /build/extracted/application/ ./
USER 10001:10001
# 8080: HTTP API; 8081: health checks and metrics (never route it to the internet).
EXPOSE 8080 8081
HEALTHCHECK --interval=30s --timeout=5s --start-period=90s --retries=3 \
    CMD wget -q -O /dev/null "http://127.0.0.1:${CLANSTATS_MANAGEMENT_PORT:-8081}/actuator/health/readiness" || exit 1
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-XX:+ExitOnOutOfMemoryError", "org.springframework.boot.loader.launch.JarLauncher"]
