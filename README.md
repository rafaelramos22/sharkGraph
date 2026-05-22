# 🦈 Shark Graph Framework

Framework en **Java 17 + Spring Boot + Spring AI** que replica los conceptos core
de [LangGraph](https://github.com/langchain-ai/langgraph) (Python):
nodos, edges, conditional edges, estado compartido, agentes LLM con memoria y workflows síncronos/asíncronos.

---

## Requisitos

| Herramienta | Version minima |
|---|---|
| Docker        | 24+  |
| Docker Compose| 2.20+|
| (Opcional) Java | 17+ |
| (Opcional) Maven | 3.9+ |

> **Ollama no necesita instalarse.** El contenedor Docker ya lo incluye junto con el modelo `llama3.2:1b`.

---

## Correr con Docker (recomendado)

### 1. Clonar el proyecto

```bash
git clone <url-del-repo>
cd LangGraph
```

### 2. Levantar todo con un comando

```bash
docker compose up --build
```

Esto hace automaticamente:
- Compila el proyecto Java con Maven dentro del contenedor
- Instala Ollama y descarga el modelo `llama3.2:1b` (~1.3 GB, solo la primera vez)
- Levanta la app en el **puerto 8080**

> ⚠️ El primer `build` tarda mas de lo normal porque descarga el modelo LLM. Las siguientes veces usa cache.

### 3. Usar el menu interactivo

Una vez que veas esto en los logs:

```
Started Main in X.XXX seconds
```

Conectate al contenedor para usar el menu de consola:

```bash
docker attach shark-graph-app
```

> La pantalla puede aparecer en blanco al conectarte — esto es normal.
> **Presiona ENTER** y aparecera el menu.

Vas a ver el menu:

```
==========================================
        SHARK GRAPH FRAMEWORK
==========================================
  1. Demo Workflow Simple (sin LLM)
  2. Demo Conditional Edge
  3. Demo Workflow Asincrono
  4. Demo Workflows en Paralelo
  5. Demo Weather (LLM + APIs)
  6. Chat con LLM [con memoria]
  7. Chat de Clima
  0. Salir
------------------------------------------
Elige una opcion:
```

Para desconectarte sin matar el contenedor: `Ctrl+P` luego `Ctrl+Q`

### 4. Usar la API REST desde Postman

Con el contenedor corriendo, la API esta disponible en:

```
http://localhost:8080/api/graphs
```

Ver [API_GUIDE.md](API_GUIDE.md) para la guia completa de endpoints.

---

## Correr en local (sin Docker)

### Requisitos previos

1. Tener [Ollama](https://ollama.com) instalado y corriendo:
```bash
ollama serve

# Si ya tenes un modelo instalado (ollama list), podes usarlo directamente.
# Si no, descargar el modelo por defecto:
ollama pull llama3.2:1b
```

2. Compilar y ejecutar:
```bash
mvn spring-boot:run
```

---

## Cambiar el modelo LLM

Por defecto usa `llama3.2:1b`. Para usar otro modelo podes sobreescribir la variable de entorno `OLLAMA_MODEL`.

### En Docker

```bash
OLLAMA_MODEL=llama3.1:8b docker compose up --build
```

> El modelo indicado se descargara automaticamente durante el build.

### En local

Setear la variable de entorno antes de correr:
```bash
SPRING_AI_OLLAMA_CHAT_MODEL=llama3.1:8b mvn spring-boot:run
```

O bien editar directamente `src/main/resources/application.properties`:
```properties
spring.ai.ollama.chat.model=llama3.1:8b
```

### Modelos recomendados

| Modelo | Tamanio | Calidad | Uso recomendado |
|---|---|---|---|
| `llama3.2:1b`  | 1.3 GB | Basica  | Pruebas rapidas |
| `llama3.2:3b`  | 2.0 GB | Media   | Uso general     |
| `llama3.1:8b`  | 4.7 GB | Buena   | Produccion      |
| `mistral:7b`   | 4.1 GB | Buena   | Alternativa     |

---

## Estructura del proyecto

```
LangGraph/
├── src/main/java/com/accenture/langgraph/
│   ├── core/           <- SharkState, SharkNode, SharkGraph, ConditionalEdge
│   ├── workflow/       <- SyncWorkflow, AsyncWorkflow
│   ├── agent/          <- SharkAgent, SpringAIAgent
│   ├── memory/         <- StateStore, InMemoryStateStore
│   ├── api/            <- GraphController, SharkGraphRegistry (REST API)
│   ├── weather/        <- Ejemplo: Weather workflow (LLM + Nominatim + OpenMeteo)
│   ├── demo/           <- DemoWorkflowService, ConsoleMenuService
│   └── Main.java
├── Dockerfile
├── docker-compose.yml
├── TECHNICAL_DOC.md    <- Documentacion tecnica del framework
├── API_GUIDE.md        <- Guia de la API REST con curls
└── DEMOS_GUIDE.md      <- Guia de los demos del menu de consola
```

---

## Documentacion

| Documento | Descripcion |
|---|---|
| [TECHNICAL_DOC.md](TECHNICAL_DOC.md) | Arquitectura, diagramas de clases y decisiones de diseno |
| [API_GUIDE.md](API_GUIDE.md)         | Guia completa de la API REST con ejemplos curl/Postman   |
| [DEMOS_GUIDE.md](DEMOS_GUIDE.md)     | Descripcion de cada demo del menu interactivo            |

---

## Conceptos implementados

| Concepto LangGraph | Implementacion Java |
|---|---|
| `StateGraph`        | `SharkGraph`           |
| `Node`              | `SharkNode` (interfaz funcional) |
| `Edge`              | `addEdge(from, to)`    |
| `Conditional Edge`  | `addConditionalEdge()` |
| `START / END`       | `SharkGraph.START / END` |
| `MemorySaver`       | `StateStore` + `InMemoryStateStore` |
| `graph.compile()`   | No necesario, directo a `new SyncWorkflow(graph)` |
| `asyncio`           | `CompletableFuture`    |
| `ChatOpenAI`        | `SpringAIAgent` + Spring AI |
