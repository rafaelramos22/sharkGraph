# ── Etapa 1: Build con Maven ──────────────────────────────────────────────────
FROM maven:3.9.6-eclipse-temurin-17 AS build

WORKDIR /app

# Copiar pom.xml primero para cachear dependencias
COPY pom.xml .
RUN mvn dependency:go-offline -q

# Copiar el codigo fuente y compilar
COPY src ./src
RUN mvn package -DskipTests -q

# ── Etapa 2: Imagen final con Ollama incluido ─────────────────────────────────
FROM eclipse-temurin:17-jre-jammy

WORKDIR /app

# Instalar Ollama
RUN apt-get update && apt-get install -y curl zstd && \
    curl -fsSL https://ollama.com/install.sh | sh && \
    apt-get clean && rm -rf /var/lib/apt/lists/*

# Descargar el modelo llama3.2:1b dentro de la imagen
# (se ejecuta ollama en background, se espera, se descarga el modelo y se apaga)
RUN ollama serve & \
    sleep 5 && \
    ollama pull ${OLLAMA_MODEL:-llama3.2:1b} && \
    pkill ollama || true

# Copiar el jar generado
COPY --from=build /app/target/*.jar app.jar

# Puerto de la API REST
EXPOSE 8080

# Variables de entorno con valores por defecto (sobreescribibles en docker-compose)
ENV SPRING_AI_OLLAMA_BASE_URL=http://localhost:11434
ENV SPRING_AI_OLLAMA_CHAT_MODEL=llama3.2:1b
ENV SERVER_PORT=8080

# Script de arranque: primero levanta Ollama, luego la app Java
COPY entrypoint.sh /entrypoint.sh
RUN chmod +x /entrypoint.sh

ENTRYPOINT ["/entrypoint.sh"]
