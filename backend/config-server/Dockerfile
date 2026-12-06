FROM maven:3.9.6-eclipse-temurin-22 AS builder

WORKDIR /app

COPY . .

RUN mvn -f pom.xml -pl config-server -am clean package -DskipTests

FROM eclipse-temurin:22-jdk-alpine AS runner

WORKDIR /app

COPY --from=builder /app/config-server/target/config-server-0.0.1-SNAPSHOT.jar /app/app.jar

EXPOSE 8010

ENTRYPOINT ["java", "-jar", "app.jar"]
