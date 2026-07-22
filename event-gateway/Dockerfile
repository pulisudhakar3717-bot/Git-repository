FROM maven:3.8.1-openjdk-17-slim as builder

WORKDIR /build

COPY pom.xml .
COPY event-gateway ./event-gateway

RUN mvn clean package -DskipTests -pl event-gateway

FROM openjdk:17-slim

WORKDIR /app

COPY --from=builder /build/event-gateway/target/event-gateway-1.0.0.jar app.jar

ENTRYPOINT ["java", "-jar", "app.jar"]

EXPOSE 8080
