FROM maven:3.9.6-eclipse-temurin-22 AS builder

WORKDIR /app

COPY . .

RUN mvn -f pom.xml -pl investment-service -am clean package -DskipTests

FROM eclipse-temurin:22-jdk-alpine AS runner

WORKDIR /app

COPY --from=builder /app/investment-service/target/investment-service-0.0.1-SNAPSHOT.jar /app/app.jar

COPY --from=builder /app/investment-service/src/main/truststore /app/truststore

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]
