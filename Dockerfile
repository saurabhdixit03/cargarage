# Builds one image that runs the whole site: the React app and the Spring Boot API.

# 1. Build the React app
FROM node:22-alpine AS web
WORKDIR /app/frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# 2. Build the Spring Boot app, with the React app inside it (tests run in CI, which has a database)
FROM eclipse-temurin:17-jdk AS api
WORKDIR /app/backend
COPY backend/ ./
COPY --from=web /app/frontend/dist/ src/main/resources/static/
RUN chmod +x mvnw && ./mvnw -B -q package -DskipTests

# 3. Run it on a Java runtime only, as a user without admin rights
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=api /app/backend/target/*.jar app.jar
RUN useradd --system --no-create-home app
USER app
ENV SPRING_PROFILES_ACTIVE=prod TZ=Asia/Kolkata
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70", "-Duser.timezone=Asia/Kolkata", "-jar", "app.jar"]