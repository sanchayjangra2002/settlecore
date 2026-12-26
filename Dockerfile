# --- frontend ---
FROM node:24-alpine AS frontend
WORKDIR /app
COPY package*.json ./
RUN npm install --no-audit --no-fund
COPY client ./client
RUN npm run build
# --- backend (Java 21 / Spring Boot) ---
FROM maven:3.9-eclipse-temurin-21 AS backend
WORKDIR /app
COPY backend/pom.xml ./pom.xml
RUN mvn -q dependency:go-offline || true
COPY backend/src ./src
COPY --from=frontend /app/client/dist ./src/main/resources/static
RUN mvn -q -DskipTests package
# --- runtime ---
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
ENV PORT=4000
COPY --from=backend /app/target/settlecore-1.0.0.jar ./settlecore.jar
EXPOSE 4000
ENTRYPOINT ["java","-jar","settlecore.jar"]
