FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B dependency:go-offline
COPY src src
RUN mvn -B clean package
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S sqlagent && adduser -S sqlagent -G sqlagent
COPY --from=build /app/target/sqlagent-1.0.0.jar app.jar
USER sqlagent
EXPOSE 8080
ENTRYPOINT ["java","-jar","app.jar"]
