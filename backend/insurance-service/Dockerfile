FROM maven:3.9.6-eclipse-temurin-22 AS builder

WORKDIR /app

COPY . .

RUN mvn -f pom.xml -pl insurance-service -am clean package -DskipTests

FROM eclipse-temurin:22-jdk-alpine AS runner

WORKDIR /app

COPY --from=builder /app/insurance-service/target/insurance-service-0.0.1-SNAPSHOT.jar /app/app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]
