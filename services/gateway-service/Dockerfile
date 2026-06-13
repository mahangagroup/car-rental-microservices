# Stage 1: Build the React/Vite frontend
# VITE_API_BASE_URL is set to /api (relative) because the frontend is served
# from the same origin as the gateway — no cross-origin requests needed.
FROM node:20-alpine AS frontend-build
ARG VITE_STRIPE_PUBLISHABLE_KEY
ARG VITE_GOOGLE_CLIENT_ID
WORKDIR /app/frontend
COPY frontend/package*.json ./
RUN npm ci
COPY frontend/ .
RUN VITE_API_BASE_URL=/api \
    VITE_STRIPE_PUBLISHABLE_KEY=${VITE_STRIPE_PUBLISHABLE_KEY} \
    VITE_GOOGLE_CLIENT_ID=${VITE_GOOGLE_CLIENT_ID} \
    npm run build

# Stage 2: Build the Spring Boot gateway (with frontend dist embedded)
FROM maven:3.9.5-eclipse-temurin-17 AS build
WORKDIR /app
COPY . .
# Overwrite any stale static files with the freshly built frontend dist
COPY --from=frontend-build /app/frontend/dist ./services/gateway-service/src/main/resources/static/
RUN mvn -B -DskipTests clean install
RUN mvn -B -DskipTests package -pl services/gateway-service

# Stage 3: Minimal runtime image
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/services/gateway-service/target/gateway-service-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
