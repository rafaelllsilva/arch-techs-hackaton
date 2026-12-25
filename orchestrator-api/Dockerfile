FROM eclipse-temurin:21-jdk-alpine AS compilacao
WORKDIR /projeto
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY src/main src/main
RUN --mount=type=cache,target=/root/.m2 sh mvnw -B -ntp -DskipTests package

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=compilacao /projeto/target/orchestrator-api.jar aplicacao.jar
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "aplicacao.jar"]
