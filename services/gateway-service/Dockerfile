FROM node:20-alpine AS frontend-build
ARG VITE_GOOGLE_CLIENT_ID
ARG VITE_STRIPE_PUBLISHABLE_KEY
WORKDIR /app/frontend
COPY frontend/package*.json ./
RUN npm ci
COPY frontend/ .
RUN VITE_API_BASE_URL=/api \
    VITE_GOOGLE_CLIENT_ID=${VITE_GOOGLE_CLIENT_ID} \
    VITE_STRIPE_PUBLISHABLE_KEY=${VITE_STRIPE_PUBLISHABLE_KEY} \
    npm run build

FROM maven:3.9.5-eclipse-temurin-17 AS build
WORKDIR /app
COPY . .
COPY --from=frontend-build /app/frontend/dist ./services/gateway-service/src/main/resources/static/
RUN mvn -B -DskipTests clean install
RUN mvn -B -DskipTests package -pl services/gateway-service

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/services/gateway-service/target/gateway-service-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
