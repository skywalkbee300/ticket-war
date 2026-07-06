FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace
COPY payment-service/gradlew* ./
COPY payment-service/gradle ./gradle
COPY payment-service/build.gradle payment-service/settings.gradle ./
COPY payment-service/src ./src
RUN if [ -f ./gradlew ]; then chmod +x ./gradlew && ./gradlew bootJar --no-daemon; else ../backend/gradlew -p . bootJar --no-daemon; fi

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /workspace/build/libs/*.jar app.jar
EXPOSE 18083
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
