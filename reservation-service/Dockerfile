FROM gradle:8.14.3-jdk21-alpine AS builder

WORKDIR /app

COPY reservation-service/build.gradle reservation-service/settings.gradle ./
COPY reservation-service/src ./src

RUN gradle clean bootJar --no-daemon

FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

COPY --from=builder /app/build/libs/*.jar app.jar

EXPOSE 18084

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
