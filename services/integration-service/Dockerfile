# integration-service - build multi-stage (contexto = raiz do monorepo)
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml .
COPY services/gateway-service/pom.xml services/gateway-service/pom.xml
COPY services/api-service/pom.xml services/api-service/pom.xml
COPY services/integration-service/pom.xml services/integration-service/pom.xml
COPY services/processing-service/pom.xml services/processing-service/pom.xml
COPY services/notification-service/pom.xml services/notification-service/pom.xml
RUN mvn -q -pl services/integration-service -am dependency:go-offline || true
COPY services/integration-service/src services/integration-service/src
RUN mvn -q -pl services/integration-service -am package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /workspace/services/integration-service/target/*.jar app.jar
EXPOSE 8082
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
