# Build stage: compiled inside the image so the result does not depend on the host toolchain.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

# Copy only the POMs first; Docker then caches the dependency download layer and re-runs it
# only when a POM actually changes.
COPY pom.xml .
COPY common-lib/pom.xml common-lib/
COPY discovery-service/pom.xml discovery-service/
COPY api-gateway/pom.xml api-gateway/
COPY auth-service/pom.xml auth-service/
COPY product-service/pom.xml product-service/
COPY order-service/pom.xml order-service/
COPY notification-service/pom.xml notification-service/
RUN mvn -B -q dependency:go-offline -pl common-lib,notification-service -am || true

COPY common-lib/src common-lib/src
COPY notification-service/src notification-service/src
RUN mvn -B -DskipTests -pl common-lib,notification-service -am package

# Runtime stage: JRE only, and a non-root user.
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S shopflow && adduser -S shopflow -G shopflow
COPY --from=build /build/notification-service/target/*.jar app.jar
RUN chown shopflow:shopflow /app/app.jar
USER shopflow

ENV JAVA_OPTS="-XX:MaxRAMPercentage=75"
EXPOSE 8080

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
