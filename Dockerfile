# Multi-stage so the runtime image carries a JRE and a JAR, not Maven and a
# source tree. Dependencies are resolved in their own layer so that a code
# change does not invalidate the dependency cache.

FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
RUN mvn -B -q clean package -DskipTests

FROM eclipse-temurin:21-jre-jammy AS runtime
WORKDIR /app

# Run as a non-root user. A process that does not need root should not have it.
RUN groupadd --system app && useradd --system --gid app --home /app app

COPY --from=build /build/target/rag-document-service-*.jar app.jar
RUN chown -R app:app /app

USER app
EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=3s --start-period=40s --retries=3 \
  CMD ["sh", "-c", "wget -q -O- http://localhost:8080/actuator/health/readiness || exit 1"]

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
