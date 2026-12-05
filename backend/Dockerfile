# ---- Étape 1 : compilation avec Maven ----
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests

# ---- Étape 2 : image finale légère (JRE seulement, utilisateur non-root) ----
FROM eclipse-temurin:17-jre
WORKDIR /app
RUN useradd -r -u 1001 stokai
COPY --from=build /app/target/stokai-1.0.0.jar app.jar
USER stokai
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
