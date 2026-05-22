package com.accenture.langgraph.demo;

import com.accenture.langgraph.agent.AsistenteGeneralAgent;
import com.accenture.langgraph.core.SharkGraph;
import com.accenture.langgraph.core.SharkState;
import com.accenture.langgraph.memory.InMemoryStateStore;
import com.accenture.langgraph.workflow.AsyncWorkflow;
import com.accenture.langgraph.workflow.SyncWorkflow;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Servicio de demostración que muestra 3 casos de uso del framework:
 *
 * 1. Workflow simple con nodos lambda (sin LLM)
 * 2. Workflow con conditional edge
 * 3. Chat con agente LLM y memoria persistente entre sesiones
 */
@Service
public class DemoWorkflowService {

    private static final Logger log = LoggerFactory.getLogger(DemoWorkflowService.class);

    private final AsistenteGeneralAgent asistenteAgent;
    private final InMemoryStateStore    stateStore;

    public DemoWorkflowService(AsistenteGeneralAgent asistenteAgent, InMemoryStateStore stateStore) {
        this.asistenteAgent = asistenteAgent;
        this.stateStore     = stateStore;
    }

    // ─── Demo 1: Workflow simple (sin LLM) ───────────────────────────────────

    public SharkState demoWorkflowSimple(String textoInput) {
        log.info("=== DEMO 1: Workflow simple ===");

        SharkGraph graph = new SharkGraph();

        graph.addNode("limpiar", state -> {
            String texto = state.get("input", String.class);
            state.put("textoProcesado", texto.trim().toLowerCase());
            return state;
        });

        graph.addNode("transformar", state -> {
            String texto = state.get("textoProcesado", String.class);
            state.put("textoProcesado", texto.toUpperCase().replace(" ", "_"));
            return state;
        });

        graph.addNode("finalizar", state -> {
            String resultado = state.get("textoProcesado", String.class);
            log.info("Resultado final: {}", resultado);
            state.put("resultado", resultado);
            // No necesitamos setFinished(true) — el edge hacia END es suficiente
            return state;
        });

        graph.setEntryPoint("limpiar");
        graph.addEdge("limpiar",    "transformar");
        graph.addEdge("transformar", "finalizar");
        graph.addEdge("finalizar",   SharkGraph.END);

        SharkState estado = new SharkState();
        estado.put("input", textoInput);

        return new SyncWorkflow(graph).run(estado);
    }

    // ─── Demo 2: Workflow con Conditional Edge ────────────────────────────────

    public SharkState demoConditionalEdge(String mensaje) {
        log.info("=== DEMO 2: Conditional Edge ===");

        SharkGraph graph = new SharkGraph();

        // Nodo clasificador
        graph.addNode("clasificar", state -> {
            String texto = state.get("input", String.class).toLowerCase();
            boolean esPositivo = texto.contains("bien") || texto.contains("excelente")
                || texto.contains("genial") || texto.contains("perfecto");
            state.put("sentimiento", esPositivo ? "POSITIVO" : "NEGATIVO");
            return state;
        });

        // Nodos de respuesta
        graph.addNode("respuestaPositiva", state -> {
            state.put("resultado", "😊 ¡Qué bueno escuchar eso! Me alegra que todo vaya bien.");
            return state;
        });

        graph.addNode("respuestaNegativa", state -> {
            state.put("resultado", "😟 Lamento escuchar eso. ¿Cómo puedo ayudarte?");
            return state;
        });

        // Conditional edge: decide según el sentimiento
        graph.setEntryPoint("clasificar");
        graph.addConditionalEdge("clasificar", state -> {
            String sentimiento = state.get("sentimiento", String.class);
            return "POSITIVO".equals(sentimiento) ? "respuestaPositiva" : "respuestaNegativa";
        });
        graph.addEdge("respuestaPositiva", SharkGraph.END);
        graph.addEdge("respuestaNegativa", SharkGraph.END);

        SharkState estado = new SharkState();
        estado.put("input", mensaje);

        SharkState resultado = new SyncWorkflow(graph).run(estado);
        log.info("Sentimiento detectado: {} → {}", resultado.get("sentimiento"), resultado.get("resultado"));
        return resultado;
    }

    // ─── Demo 3: Chat con LLM y memoria persistente ──────────────────────────

    public String chat(String sessionId, String userMessage) {
        log.info("=== DEMO 3: Chat con memoria | Session: {} ===", sessionId);

        // Construir grafo con el agente LLM
        SharkGraph graph = new SharkGraph();
        graph.addNode("asistente", asistenteAgent);
        graph.setEntryPoint("asistente");
        graph.addEdge("asistente", SharkGraph.END);

        // Cargar estado previo (memoria de conversación)
        SharkState state = stateStore.load(sessionId).orElse(new SharkState());
        state.put("input", userMessage);

        // Ejecutar el workflow
        SharkState resultado = new SyncWorkflow(graph).run(state);

        // Persistir el estado actualizado (con el nuevo historial)
        stateStore.save(sessionId, resultado);

        return resultado.get("lastResponse", String.class);
    }

    // ─── Demo 4: Workflow asincrono con CompletableFuture ────────────────────

    public void demoAsync() {
        log.info("=== DEMO 4: Workflow Asincrono ===");

        SharkGraph graph = new SharkGraph();

        // Nodo 1: simula consulta a una API externa
        graph.addNode("consultarAPI", state -> {
            log.info("  [{}] Consultando API externa...", Thread.currentThread().getName());
            simulateDelay(1000);
            state.put("datosAPI", "{ precio: 100, moneda: USD }");
            log.info("  [{}] API respondio OK", Thread.currentThread().getName());
            return state;
        });

        // Nodo 2: procesa los datos recibidos
        graph.addNode("procesarDatos", state -> {
            log.info("  [{}] Procesando datos...", Thread.currentThread().getName());
            simulateDelay(800);
            String datos = state.get("datosAPI", String.class);
            state.put("resultado", "Datos procesados: " + datos);
            log.info("  [{}] Procesamiento completo", Thread.currentThread().getName());
            return state;
        });

        // Nodo 3: notificacion final
        graph.addNode("notificar", state -> {
            log.info("  [{}] Enviando notificacion...", Thread.currentThread().getName());
            simulateDelay(500);
            state.put("notificacion", "Notificacion enviada al usuario");
            log.info("  [{}] Notificacion OK", Thread.currentThread().getName());
            return state;
        });

        graph.addEdge(SharkGraph.START, "consultarAPI");
        graph.addEdge("consultarAPI",   "procesarDatos");
        graph.addEdge("procesarDatos",  "notificar");
        graph.addEdge("notificar",      SharkGraph.END);

        long inicio = System.currentTimeMillis();

        // runAsync no bloquea el hilo principal
        new AsyncWorkflow(graph).runAsync(new SharkState())
            .thenAccept(resultado -> {
                long fin = System.currentTimeMillis();
                log.info("  Workflow asincrono completado en {} ms", fin - inicio);
                log.info("  Resultado: {}", resultado.get("resultado"));
                log.info("  Notificacion: {}", resultado.get("notificacion"));
            })
            .exceptionally(ex -> {
                log.error("  Error en workflow asincrono: {}", ex.getMessage());
                return null;
            })
            .join(); // join aquí solo para esperar a que termine el demo, en un caso real podríamos no bloquear el hilo principal
    }

    // ─── Demo 5: Multiples workflows en paralelo ─────────────────────────────

    public void demoAsyncParalelo() {
        log.info("=== DEMO 5: Multiples Workflows en Paralelo ===");

        java.util.List<String> tareas = java.util.List.of("Tarea-A", "Tarea-B", "Tarea-C");
        long inicio = System.currentTimeMillis();

        // Lanzar los 3 workflows al mismo tiempo
        java.util.List<java.util.concurrent.CompletableFuture<SharkState>> futuros = tareas.stream()
            .map(tarea -> {
                SharkGraph graph = new SharkGraph();
                graph.addNode("procesar", state -> {
                    log.info("  [{}] Procesando {}...", Thread.currentThread().getName(), tarea);
                    simulateDelay(1000);
                    state.put("resultado", tarea + " completada");
                    return state;
                });
                graph.addEdge(SharkGraph.START, "procesar");
                graph.addEdge("procesar", SharkGraph.END);

                SharkState estado = new SharkState();
                estado.put("nombre", tarea);
                return new AsyncWorkflow(graph).runAsync(estado);
            })
            .toList();

        // Esperar a que terminen TODOS en paralelo
        java.util.concurrent.CompletableFuture.allOf(futuros.toArray(new java.util.concurrent.CompletableFuture[0]))
            .thenRun(() -> {
                long fin = System.currentTimeMillis();
                log.info("  Todos los workflows finalizaron en {} ms (esperado ~1000ms, no ~3000ms)", fin - inicio);
                futuros.forEach(f -> log.info("  -> {}", f.join().get("resultado")));
            })
            .join();
    }

    // ─── Utilidad ─────────────────────────────────────────────────────────────

    private void simulateDelay(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}
