# Shark Graph Framework — Documentacion Tecnica
**Version:** 1.0.0  
**Stack:** Java 17 · Spring Boot 3.3.6 · Spring AI 1.0.0-M6  
**Paquete base:** `com.accenture.langgraph`
---
## 1. Vision General
Shark Graph es un framework que replica los conceptos core de **LangGraph** (Python) en el ecosistema Java + Spring AI.
Permite construir **workflows basados en grafos dirigidos** donde:
- Los **nodos** son unidades de procesamiento (funciones o agentes LLM)
- Los **edges** definen el flujo entre nodos
- El **estado** es un objeto compartido que viaja y se acumula a lo largo de toda la ejecucion
- Los **agentes** tienen **memoria**: recuerdan el historial completo de la conversacion
---
## 2. Arquitectura de Paquetes
```
com.accenture.langgraph
│
├── core/                        <- Modelo del grafo
│   ├── SharkState.java          <- Estado compartido
│   ├── SharkNode.java           <- Interfaz funcional de nodo
│   ├── ConditionalEdge.java     <- Interfaz de arista condicional
│   └── SharkGraph.java          <- Registro de nodos y edges
│
├── workflow/                    <- Motor de ejecucion
│   ├── SharkWorkflow.java       <- Interfaz principal
│   ├── SyncWorkflow.java        <- Ejecucion sincrona / stream
│   └── AsyncWorkflow.java       <- Ejecucion con CompletableFuture
│
├── agent/                       <- Agentes con LLM
│   ├── SharkAgent.java          <- Interfaz del agente
│   └── SpringAIAgent.java       <- Implementacion base con Spring AI
│
├── memory/                      <- Persistencia de estado
│   ├── StateStore.java          <- Interfaz de persistencia
│   └── InMemoryStateStore.java  <- Implementacion en ConcurrentHashMap
│
├── demo/                        <- Ejemplos de uso
│   ├── AsistenteGeneralAgent.java   <- movido a agent/
│   └── DemoWorkflowService.java
│
└── Main.java                    <- Entry point Spring Boot
```
---
## 3. Diagrama de Clases
```
+-------------------------------------------------------------+
|                          CORE                               |
|                                                             |
|  <<interface>>       <<interface>>       SharkState         |
|  SharkNode           ConditionalEdge     ----------         |
|  ----------          ---------------     +put(key,val)      |
|  +process(           +evaluate(          +get(key)          |
|    SharkState)         SharkState)       +addMessage()      |
|    :SharkState         :String           +getHistory()      |
|                                          +copy()            |
|                                          +setFinished()     |
|                                                             |
|                    SharkGraph                               |
|                    ----------                               |
|                    START = "__START__"                      |
|                    END   = "__END__"                        |
|                    -nodes: Map<String, SharkNode>           |
|                    -edges: Map<String, String>              |
|                    -conditionalEdges: Map<String,           |
|                                       ConditionalEdge>      |
|                    +addNode()                               |
|                    +addEdge()        <- auto-detecta START  |
|                    +addConditionalEdge()                    |
|                    +setEntryPoint()                         |
|                    +resolveNext()    <- logica de routing   |
+-------------------------------------------------------------+
+-------------------------------------------------------------+
|                        WORKFLOW                             |
|                                                             |
|  <<interface>>                                              |
|  SharkWorkflow                                              |
|  +run(SharkState)       : SharkState                        |
|  +stream(SharkState)    : List<SharkState>                  |
|  +runAsync(SharkState)  : CompletableFuture<SharkState>     |
|         ^                        ^                          |
|         |                        |                          |
|  SyncWorkflow             AsyncWorkflow                     |
|  Ejecuta nodo             Encadena nodos via                |
|  por nodo en              CompletableFuture                 |
|  el hilo actual           .supplyAsync() + thenCompose()    |
+-------------------------------------------------------------+
+-------------------------------------------------------------+
|                          AGENT                              |
|                                                             |
|  <<interface>>                                              |
|  SharkAgent  extends SharkNode                              |
|  +getSystemPrompt() : String                                |
|  +invoke(msg, history) : String                             |
|         ^                                                   |
|         |                                                   |
|  <<abstract>>                                               |
|  SpringAIAgent                                              |
|  -chatClient: ChatClient   <- Spring AI                     |
|  -systemPrompt: String                                      |
|  +process(SharkState)      <- implementa SharkNode          |
|    1. lee state.get("input")                                |
|    2. llama invoke() con historial completo                 |
|    3. agrega mensajes al historial (memoria)                |
|    4. guarda respuesta en state                             |
|         ^                                                   |
|         |                                                   |
|  AsistenteGeneralAgent  (ejemplo concreto)                  |
+-------------------------------------------------------------+
+-------------------------------------------------------------+
|                         MEMORY                              |
|                                                             |
|  <<interface>>                                              |
|  StateStore                                                 |
|  +save(sessionId, SharkState)                               |
|  +load(sessionId) : Optional<SharkState>                    |
|  +delete(sessionId)                                         |
|  +exists(sessionId) : boolean                               |
|         ^                                                   |
|         |                                                   |
|  InMemoryStateStore  (@Component)                           |
|  -store: ConcurrentHashMap<String, SharkState>              |
|  Guarda copias del estado (thread-safe)                     |
+-------------------------------------------------------------+
```
---
## 4. Flujo de Ejecucion — SyncWorkflow
```
workflow.run(estadoInicial)
         |
         v
  obtiene entryPoint del SharkGraph
         |
         v
+-----------------------------------------------+
|  currentNode == END o state.isFinished()?     |
|                                               |
|  SI ----------------------------------------> retornar estado final
|                                               |
|  NO                                           |
|   |                                           |
|   v                                           |
|  graph.getNode(currentNode)                   |
|   |                                           |
|   v                                           |
|  node.process(state) -> estado actualizado    |
|   |                                           |
|   v                                           |
|  graph.resolveNext(currentNode, state)        |
|   |                                           |
|   +- ConditionalEdge? -> evaluate(state)      |
|   +- Edge simple?     -> valor del edge       |
|   +- ninguno?         -> END                  |
|                                               |
|  (volver al inicio del while)                 |
+-----------------------------------------------+
```
---
## 5. Flujo de Ejecucion — AsyncWorkflow
```
workflow.runAsync(estadoInicial)
         |
         v
  CompletableFuture.supplyAsync(nodo1)  <- hilo del ForkJoinPool
         |
         v  thenCompose()
  CompletableFuture.supplyAsync(nodo2)  <- puede ser otro hilo
         |
         v  thenCompose()
  CompletableFuture.supplyAsync(nodo3)  <- puede ser otro hilo
         |
         v
  CompletableFuture<SharkState> (resultado final)
         |
         +-- .thenAccept()     <- callback cuando termina
         +-- .exceptionally()  <- manejo de errores
         +-- .join()           <- bloquear si necesitas esperar
Paralelo con allOf():
  runAsync(workflow-A) --+
  runAsync(workflow-B) --+--> CompletableFuture.allOf() --> callback final
  runAsync(workflow-C) --+
  tiempo total aprox = el mas lento (no la suma de todos)
```
---
## 6. Flujo de Memoria del Agente
```
Primera llamada (sessionId = "abc")
---------------------------------------------
  stateStore.load("abc")  ->  Optional.empty()
  new SharkState()  ->  historial = []
  state.put("input", "Hola, soy Rafa")
  workflow.run(state)
    +-- SpringAIAgent.process(state)
          +-- invoke("Hola, soy Rafa", [])    <- historial vacio
          +-- state.addMessage(UserMessage)
          +-- state.addMessage(AssistantMessage)
  stateStore.save("abc", state)
  historial guardado: [UserMsg, AssistantMsg]
Segunda llamada (sessionId = "abc")
---------------------------------------------
  stateStore.load("abc")  ->  SharkState con historial previo
  state.put("input", "Como me llamo?")
  workflow.run(state)
    +-- SpringAIAgent.process(state)
          +-- invoke("Como me llamo?",          <- con historial!
          |         [UserMsg, AssistantMsg])
          +-- state.addMessage(UserMessage)
          +-- state.addMessage(AssistantMessage)
  stateStore.save("abc", state)
  historial: [UserMsg, AssistantMsg, UserMsg, AssistantMsg]
```
---
## 7. Mecanismo de Routing — resolveNext()
```java
public String resolveNext(String currentNode, SharkState state) {
    // Prioridad 1: ConditionalEdge (logica dinamica)
    if (conditionalEdges.containsKey(currentNode)) {
        return conditionalEdges.get(currentNode).evaluate(state);
    }
    // Prioridad 2: Edge simple (mapeo estatico)
    if (edges.containsKey(currentNode)) {
        return edges.get(currentNode);
    }
    // Default: fin del workflow
    return END;
}
```
### Ejemplo con Conditional Edge
```
               +--------------+
               |  clasificar  |
               +------+-------+
                      |
         ConditionalEdge.evaluate(state)
                      |
         +------------+-------------+
         |                          |
    "POSITIVO"                 "NEGATIVO"
         |                          |
         v                          v
+------------------+     +-------------------+
| respuestaPositiva|     | respuestaNegativa  |
+--------+---------+     +---------+---------+
         |                         |
         +-----------+-------------+
                     |
                   __END__
```
---
## 8. Comparativa con LangGraph Python
| Concepto         | LangGraph Python                  | Shark Graph Java                          |
|------------------|-----------------------------------|-------------------------------------------|
| Estado           | `TypedDict` / `Annotated`         | `SharkState` (Map + historial)            |
| Nodo             | funcion `def node(state)`         | `SharkNode` (`@FunctionalInterface`)      |
| Edge             | `graph.add_edge(A, B)`            | `graph.addEdge("A", "B")`                 |
| Conditional Edge | `graph.add_conditional_edges()`   | `graph.addConditionalEdge()`              |
| Entry point      | `graph.add_edge(START, "nodo")`   | `graph.addEdge(START, "nodo")` o `setEntryPoint()` |
| Fin              | `graph.add_edge("nodo", END)`     | `graph.addEdge("nodo", END)`              |
| Compilar         | `graph.compile()`                 | No necesario, directo a `new SyncWorkflow(graph)` |
| Memoria          | `MemorySaver` / `checkpointer`    | `StateStore` + `InMemoryStateStore`       |
| Async            | `asyncio`                         | `CompletableFuture`                       |
| Agente LLM       | `ChatOpenAI` + `ToolNode`         | `SpringAIAgent` + `ChatClient`            |
---
## 9. Contratos de las Interfaces Principales
### SharkNode
```java
@FunctionalInterface
public interface SharkNode {
    SharkState process(SharkState state);
    // Recibe estado -> lo modifica -> lo retorna
    // Puede ser lambda, clase anonima o clase completa
}
```
### ConditionalEdge
```java
@FunctionalInterface
public interface ConditionalEdge {
    String evaluate(SharkState state);
    // Evalua el estado y retorna el NOMBRE del siguiente nodo
}
```
### SharkWorkflow
```java
public interface SharkWorkflow {
    SharkState run(SharkState initialState);                   // sincrono, bloquea
    List<SharkState> stream(SharkState initialState);         // snapshot por cada nodo
    CompletableFuture<SharkState> runAsync(SharkState state); // no bloquea
}
```
### StateStore
```java
public interface StateStore {
    void save(String sessionId, SharkState state);
    Optional<SharkState> load(String sessionId);
    void delete(String sessionId);
    boolean exists(String sessionId);
}
```
---
## 10. Decisiones de Diseno
| Decision | Razon |
|---|---|
| `SharkNode` como `@FunctionalInterface` | Permite definir nodos como lambdas, muy expresivo y conciso |
| `SharkState` con `Map<String,Object>` | Flexible, no requiere crear una clase por cada workflow |
| `SharkState.copy()` en stream | Evita que snapshots anteriores muten cuando el estado cambia |
| `ConcurrentHashMap` en StateStore | Thread-safe para workflows async sin sincronizacion manual |
| `resolveNext()` con prioridad Conditional > Simple | Mismo comportamiento que LangGraph Python |
| `addEdge(START, x)` auto-setea entryPoint | Paridad sintactica con Python `add_edge(START, "nodo")` |
| `setFinished(true)` como escape | Permite corte de emergencia sin necesidad de un edge a END |
| `SpringAIAgent` como clase abstracta | El desarrollador solo define el system prompt |
| No se usa JGraphT | El grafo de ejecucion es conceptualmente diferente a un grafo matematico |
---
## 11. Como Extender el Framework
### Crear un agente personalizado
```java
@Component
public class AnalistaFinancieroAgent extends SpringAIAgent {
    public AnalistaFinancieroAgent(ChatClient.Builder builder) {
        super(builder, "Eres un analista financiero experto. Responde en espanol.");
    }
    @Override
    public SharkState process(SharkState state) {
        // logica pre-LLM
        SharkState resultado = super.process(state); // llamada al LLM con memoria
        // logica post-LLM
        return resultado;
    }
}
```
### Implementar un StateStore persistente (ej: Redis)
```java
@Component
public class RedisStateStore implements StateStore {
    // Implementar save/load contra Redis
    // Requiere serializar/deserializar SharkState a JSON
}
```
### Crear un workflow con bucle (loop)
```java
graph.addNode("razonar", state -> { ... });
graph.addNode("actuar",  state -> { ... });
graph.addEdge(START, "razonar");
graph.addEdge("razonar", "actuar");
graph.addConditionalEdge("actuar", state -> {
    int iteraciones = (int) state.get("iteraciones");
    return iteraciones < 3 ? "razonar" : END; // vuelve hasta 3 veces
});
```
---
## 12. Dependencias (pom.xml)
| Dependencia | Version | Proposito |
|---|---|---|
| `spring-boot-starter-parent` | 3.3.6 | Base Spring Boot |
| `spring-ai-openai-spring-boot-starter` | 1.0.0-M6 | Cliente LLM (OpenAI) |
| `lombok` | managed | Reducir boilerplate |
| `spring-boot-starter-test` | managed | Testing |
**Repositorio adicional requerido:**
```xml
<repository>
    <id>spring-milestones</id>
    <url>https://repo.spring.io/milestone</url>
</repository>
```
**Configuracion minima (application.properties):**
```properties
spring.main.web-application-type=none
spring.ai.openai.api-key=${OPENAI_API_KEY:demo-key}
spring.ai.openai.chat.options.model=gpt-4o-mini
```
