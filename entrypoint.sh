#!/bin/bash
# Iniciar Ollama en background
ollama serve &
OLLAMA_PID=$!

# Esperar a que Ollama este listo
echo "Esperando a que Ollama inicie..."
until curl -s http://localhost:11434/api/tags > /dev/null 2>&1; do
    sleep 1
done
echo "Ollama listo."

# Iniciar la aplicacion Java
exec java -jar /app/app.jar
