FROM maven:3.9.5-eclipse-temurin-17 AS build
WORKDIR /app
COPY . .
RUN mvn -B -DskipTests clean install
RUN mvn -B -DskipTests package -pl services/auth-service

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/services/auth-service/target/auth-service-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "app.jar"]