# Shark Graph Framework — Guia de Ejemplos
Esta guia describe cada demo disponible en el menu interactivo de consola.
---
## Como ejecutar
```bash
mvn spring-boot:run
```
Al arrancar, aparece el menu principal:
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
Elige una opcion: _
```
Escribe el numero y presiona ENTER. Al terminar cada demo, presiona ENTER para volver al menu.
---
## Demo 1 — Workflow Simple (sin LLM)
**Opcion:** `1`
Muestra el concepto mas basico del framework: un grafo con 3 nodos encadenados
que procesan un texto de forma secuencial, sin ninguna llamada a LLM.
### Flujo
```
[__START__]
     |
     v
  [limpiar]      <- trim() + toLowerCase()
     |
     v
  [transformar]  <- toUpperCase() + reemplaza espacios por _
     |
     v
  [finalizar]    <- guarda el resultado en el estado
     |
     v
 [__END__]
```
### Ejemplo
```
Ingresa un texto:  Hola Mundo desde Shark Graph
Resultado:         HOLA_MUNDO_DESDE_SHARK_GRAPH
```
### Conceptos que ilustra
- Creacion de nodos como lambdas (`state -> { ... }`)
- Encadenamiento de edges simples
- Uso del `SharkState` para pasar datos entre nodos
- `setEntryPoint()` y `addEdge()` hacia `SharkGraph.END`
---
## Demo 2 — Conditional Edge
**Opcion:** `2`
Muestra como el grafo puede tomar decisiones dinamicas segun el contenido
del estado. Un nodo clasificador evalua el texto y elige el camino a seguir.
### Flujo
```
[__START__]
     |
     v
  [clasificar]          <- detecta si el mensaje es positivo o negativo
     |
     | ConditionalEdge.evaluate(state)
     |
  +--+------------------+
  |                     |
  v                     v
[respuestaPositiva]  [respuestaNegativa]
  |                     |
  +----------+----------+
             |
             v
         [__END__]
```
### Ejemplo
```
Ingresa un mensaje:  Todo esta genial hoy
Sentimiento:         POSITIVO
Respuesta:           Me alegra que todo vaya bien.
Ingresa un mensaje:  Estoy teniendo un mal dia
Sentimiento:         NEGATIVO
Respuesta:           Lamento escuchar eso. Como puedo ayudarte?
```
### Conceptos que ilustra
- `addConditionalEdge()` con logica de routing
- Bifurcacion del grafo segun el estado
- El estado como portador de decision (`state.get("sentimiento")`)
---
## Demo 3 — Workflow Asincrono
**Opcion:** `3`
Muestra como ejecutar un workflow de forma no bloqueante usando `CompletableFuture`.
Cada nodo se ejecuta en un hilo del `ForkJoinPool`, liberando el hilo principal.
### Flujo
```
[__START__]
     |
     v
  [consultarAPI]     <- simula llamada HTTP (1000ms) en ForkJoinPool-worker-1
     |  thenCompose()
     v
  [procesarDatos]    <- simula procesamiento (800ms) en ForkJoinPool-worker-2
     |  thenCompose()
     v
  [notificar]        <- simula notificacion (500ms) en ForkJoinPool-worker-1
     |
     v
 [__END__]
```
### Ejemplo de log
```
[ForkJoinPool-worker-1] Consultando API externa...
[ForkJoinPool-worker-1] API respondio OK
[ForkJoinPool-worker-2] Procesando datos...
[ForkJoinPool-worker-2] Procesamiento completo
[ForkJoinPool-worker-1] Enviando notificacion...
Workflow asincrono completado en 2307 ms
```
### Conceptos que ilustra
- `AsyncWorkflow.runAsync()` retorna `CompletableFuture<SharkState>`
- Encadenamiento con `.thenAccept()` y `.exceptionally()`
- Cada nodo puede correr en un hilo diferente
- `.join()` para esperar el resultado (opcional en produccion)
---
## Demo 4 — Workflows en Paralelo
**Opcion:** `4`
Muestra como lanzar multiples workflows independientes al mismo tiempo
usando `CompletableFuture.allOf()`. El tiempo total es el del workflow mas lento,
no la suma de todos.
### Flujo
```
runAsync(workflow Tarea-A) --> ForkJoinPool-worker-1  (1000ms)  --|
runAsync(workflow Tarea-B) --> ForkJoinPool-worker-2  (1000ms)  --|--> allOf() --> callback
runAsync(workflow Tarea-C) --> ForkJoinPool-worker-3  (1000ms)  --|
Tiempo total: ~1000ms  (no ~3000ms)
```
### Ejemplo de log
```
[worker-1] Procesando Tarea-A...
[worker-2] Procesando Tarea-B...
[worker-3] Procesando Tarea-C...
Todos los workflows finalizaron en 1007 ms
-> Tarea-A completada
-> Tarea-B completada
-> Tarea-C completada
```
### Conceptos que ilustra
- Multiples instancias de `AsyncWorkflow` corriendo en paralelo
- `CompletableFuture.allOf()` para esperar al ultimo
- Diferencia entre ejecucion secuencial (~3000ms) vs paralela (~1000ms)
---
## Demo 5 — Weather (LLM + APIs externas)
**Opcion:** `5`
Muestra un workflow real de 3 nodos que combina un LLM con dos APIs publicas
para responder preguntas de temperatura en lenguaje natural.
### Flujo
```
[__START__]
     |
     v
  [extraerLocalidad]    <- LLM Ollama: extrae el lugar del texto libre
     |                     Input:  "dame la temperatura de jujuy"
     |                     Output: {"location": "Jujuy, Argentina"}
     v
  [obtenerCoordenadas]  <- API Nominatim: localidad -> lat/lon
     |                     GET nominatim.openstreetmap.org/search?q=Jujuy,Argentina
     |                     Output: lat=-23.15, lon=-66.11
     v
  [obtenerTemperatura]  <- API Open-Meteo: lat/lon -> temperatura
     |                     GET api.open-meteo.com/v1/forecast?latitude=...
     |                     Output: 12.5 grados, viento 8km/h
     v
 [__END__]
```
### Ejemplo
```
Ingresa tu consulta de clima:  dame la temperatura de jujuy
Consultando...
Agente: Temperatura en Jujuy, Argentina: 12.5 C | Viento: 8.2 km/h | Condicion: Parcialmente nublado
```
### Conceptos que ilustra
- Nodo LLM que extrae informacion estructurada (JSON) de texto libre
- Nodos de integracion con APIs REST usando `RestTemplate`
- Propagacion de datos entre nodos via `SharkState`
- Manejo de errores con `state.setFinished(true)`
### Requiere
- Ollama corriendo en `http://localhost:11434`
- Modelo `llama3.2:1b` (o mayor) instalado
- Conexion a internet para Nominatim y Open-Meteo
---
## Demo 6 — Chat con LLM y Memoria
**Opcion:** `6`
Es el demo mas completo. Inicia una sesion de chat interactivo con un agente LLM
que recuerda toda la conversacion. Usa el `InMemoryStateStore` para persistir
el historial entre mensajes.
### Como funciona la memoria
```
Mensaje 1: "hola me llamo Rafa"
  stateStore.load(sessionId) -> historial = []
  LLM recibe: [SystemMsg, UserMsg("hola me llamo Rafa")]
  stateStore.save(sessionId, state)
  historial guardado: [UserMsg, AssistantMsg]
Mensaje 2: "como me llamo?"
  stateStore.load(sessionId) -> historial = [UserMsg, AssistantMsg]
  LLM recibe: [SystemMsg, UserMsg("hola..."), AssistantMsg("Hola Rafa!"), UserMsg("como me llamo?")]
  Respuesta: "Te llamas Rafa, me lo dijiste antes!"
  stateStore.save(sessionId, state)
```
### Ejemplo en consola
```
Session ID: chat-a3f9b2c1
Escribe 'exit' para volver al menu.
Vos: hola me llamo Rafa y soy desarrollador Java
Agente: Hola Rafa! Es un placer conocerte. El desarrollo en Java es muy interesante!
Vos: cuantos anios llevo programando si te dije que empece en 2010?
Agente: Si empezaste en 2010, llevas aproximadamente 16 anios programando!
Vos: como me llamo y a que me dedico?
Agente: Te llamas Rafa y eres desarrollador Java.
Vos: exit
Chat finalizado. Historial guardado con session: chat-a3f9b2c1
```
### Conceptos que ilustra
- `StateStore` para persistencia del historial entre llamadas
- `SpringAIAgent` que envía el historial completo al LLM en cada invocacion
- Session management con `sessionId` unico por conversacion
- Loop interactivo con salida por comando `exit`
### Requiere
- Ollama corriendo con modelo configurado
---
## Demo 7 — Chat de Clima
**Opcion:** `7`
Combina el Demo 5 (Weather) con una interfaz de chat en loop. Podes hacer
multiples consultas de clima sin volver al menu.
### Ejemplo en consola
```
Escribe 'exit' para volver al menu.
Vos: temperatura en mendoza
Agente: Temperatura en Mendoza, Argentina: 9.0 C | Viento: 12.0 km/h | Condicion: Cielo despejado
Vos: y en ushuaia?
Agente: Temperatura en Ushuaia, Argentina: 1.5 C | Viento: 25.0 km/h | Condicion: Nieve
Vos: exit
Chat de clima finalizado.
```
### Conceptos que ilustra
- Reutilizacion del `WeatherWorkflowService` en un contexto interactivo
- Loop de consultas sin estado compartido entre preguntas (cada consulta es independiente)
### Requiere
- Ollama corriendo con modelo configurado
- Conexion a internet
---
## Resumen comparativo
| Demo | LLM | APIs externas | Memoria | Async | Complejidad |
|------|-----|---------------|---------|-------|-------------|
| 1 - Workflow Simple      | No  | No  | No  | No  | Basica      |
| 2 - Conditional Edge     | No  | No  | No  | No  | Basica      |
| 3 - Workflow Asincrono   | No  | No  | No  | Si  | Media       |
| 4 - Workflows Paralelos  | No  | No  | No  | Si  | Media       |
| 5 - Weather              | Si  | Si  | No  | No  | Alta        |
| 6 - Chat con Memoria     | Si  | No  | Si  | No  | Alta        |
| 7 - Chat de Clima        | Si  | Si  | No  | No  | Alta        |
---
## Notas generales
- Los logs de Spring/Ollama aparecen mezclados con la salida del menu. Es normal.
- Si Ollama no esta corriendo, los demos 5, 6 y 7 fallaran con un mensaje de error.
- La memoria del Demo 6 vive en RAM — se pierde al reiniciar la aplicacion.
- Podes abrir el chat (Demo 6) varias veces con distintas sesiones y cada una tendra su propio historial.
