FROM maven:3.8.1-openjdk-17-slim as builder

WORKDIR /build

COPY pom.xml .
COPY account-service ./account-service

RUN mvn clean package -DskipTests -pl account-service

FROM openjdk:17-slim

WORKDIR /app

COPY --from=builder /build/account-service/target/account-service-1.0.0.jar app.jar

ENTRYPOINT ["java", "-jar", "app.jar"]

EXPOSE 8081
