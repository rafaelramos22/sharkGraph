package com.accenture.langgraph.api;

import com.accenture.langgraph.core.SharkGraph;
import com.accenture.langgraph.core.SharkNode;
import com.accenture.langgraph.core.SharkState;
import com.accenture.langgraph.workflow.SyncWorkflow;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Set;

/**
 * REST Controller para gestionar SharkGraphs por API.
 *
 * Flujo tipico desde Postman:
 *
 *  1. POST /api/graphs                         <- crear grafo "weatherGraph"
 *  2. GET  /api/graphs/nodes/available         <- ver tools disponibles
 *  3. POST /api/graphs/weatherGraph/nodes      <- agregar nodo "extraerLocalidad"
 *  4. POST /api/graphs/weatherGraph/nodes      <- agregar nodo "obtenerCoordenadas"
 *  5. POST /api/graphs/weatherGraph/nodes      <- agregar nodo "obtenerTemperatura"
 *  6. POST /api/graphs/weatherGraph/edges      <- conectar __START__ -> extraerLocalidad
 *  7. POST /api/graphs/weatherGraph/edges      <- conectar extraerLocalidad -> obtenerCoordenadas
 *  8. POST /api/graphs/weatherGraph/edges      <- conectar obtenerCoordenadas -> obtenerTemperatura
 *  9. POST /api/graphs/weatherGraph/edges      <- conectar obtenerTemperatura -> __END__
 * 10. POST /api/graphs/weatherGraph/run        <- ejecutar con { "input": "temperatura en jujuy" }
 */
@RestController
@RequestMapping("/api/graphs")
public class GraphController {

    private static final Logger log = LoggerFactory.getLogger(GraphController.class);

    private final SharkGraphRegistry registry;

    public GraphController(SharkGraphRegistry registry) {
        this.registry = registry;
    }

    // ─── 1. Crear un grafo con nombre ─────────────────────────────────────────

    @PostMapping
    public ResponseEntity<?> createGraph(@RequestBody GraphApiDtos.CreateGraphRequest request) {
        try {
            registry.create(request.graphId());
            log.info("Grafo creado: {}", request.graphId());
            return ResponseEntity.ok(Map.of(
                "message", "Grafo creado exitosamente",
                "graphId", request.graphId()
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ─── 2. Listar grafos existentes ──────────────────────────────────────────

    @GetMapping
    public ResponseEntity<?> listGraphs() {
        Set<String> ids = registry.listGraphIds();
        return ResponseEntity.ok(Map.of(
            "total", ids.size(),
            "graphs", ids
        ));
    }

    // ─── 3. Ver info de un grafo ──────────────────────────────────────────────

    @GetMapping("/{graphId}")
    public ResponseEntity<?> getGraph(@PathVariable String graphId) {
        try {
            SharkGraph graph = registry.get(graphId);
            return ResponseEntity.ok(new GraphApiDtos.GraphInfoResponse(
                graphId,
                graph.getNodes().keySet(),
                graph.getEdges(),
                graph.getNodes().isEmpty() ? null : graph.getEntryPointSafe()
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ─── 4. Ver tools (beans SharkNode) disponibles ───────────────────────────

    @GetMapping("/nodes/available")
    public ResponseEntity<?> listAvailableNodes() {
        Set<String> nodes = registry.listAvailableNodes();
        return ResponseEntity.ok(Map.of(
            "total", nodes.size(),
            "availableNodes", nodes
        ));
    }

    // ─── 5. Agregar un nodo a un grafo ────────────────────────────────────────

    @PostMapping("/{graphId}/nodes")
    public ResponseEntity<?> addNode(
            @PathVariable String graphId,
            @RequestBody GraphApiDtos.AddNodeRequest request) {
        try {
            SharkGraph graph    = registry.get(graphId);
            SharkNode  node     = registry.resolveNode(request.beanName());
            graph.addNode(request.nodeName(), node);
            log.info("Nodo '{}' (bean: '{}') agregado al grafo '{}'",
                request.nodeName(), request.beanName(), graphId);
            return ResponseEntity.ok(Map.of(
                "message",  "Nodo agregado exitosamente",
                "graphId",  graphId,
                "nodeName", request.nodeName(),
                "beanName", request.beanName()
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ─── 6. Agregar un edge a un grafo ────────────────────────────────────────

    @PostMapping("/{graphId}/edges")
    public ResponseEntity<?> addEdge(
            @PathVariable String graphId,
            @RequestBody GraphApiDtos.AddEdgeRequest request) {
        try {
            SharkGraph graph = registry.get(graphId);

            // Validar que los nodos referenciados existan en el grafo
            // (excepto __START__ y __END__ que son constantes del framework)
            java.util.List<String> warnings = new java.util.ArrayList<>();

            if (!SharkGraph.START.equals(request.from()) && !SharkGraph.END.equals(request.from())
                    && !graph.hasNode(request.from())) {
                warnings.add("El nodo origen '" + request.from() + "' no existe en el grafo. Agregalo antes con POST /nodes.");
            }
            if (!SharkGraph.START.equals(request.to()) && !SharkGraph.END.equals(request.to())
                    && !graph.hasNode(request.to())) {
                warnings.add("El nodo destino '" + request.to() + "' no existe en el grafo. Agregalo antes con POST /nodes.");
            }

            graph.addEdge(request.from(), request.to());
            log.info("Edge '{}' -> '{}' agregado al grafo '{}'", request.from(), request.to(), graphId);

            java.util.Map<String, Object> response = new java.util.LinkedHashMap<>();
            response.put("message", "Edge agregado exitosamente");
            response.put("graphId", graphId);
            response.put("from",    request.from());
            response.put("to",      request.to());
            if (!warnings.isEmpty()) {
                response.put("warnings", warnings);
            }
            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ─── 7. Ejecutar un grafo ─────────────────────────────────────────────────

    @PostMapping("/{graphId}/run")
    public ResponseEntity<?> runGraph(
            @PathVariable String graphId,
            @RequestBody GraphApiDtos.RunGraphRequest request) {
        try {
            SharkGraph graph = registry.get(graphId);

            SharkState estadoInicial = new SharkState();
            estadoInicial.put("input", request.input());

            log.info("Ejecutando grafo '{}' con input: {}", graphId, request.input());
            SharkState resultado = new SyncWorkflow(graph).run(estadoInicial);

            String respuesta = resultado.get("respuestaFinal", String.class);
            String error     = resultado.get("error", String.class);

            return ResponseEntity.ok(new GraphApiDtos.RunGraphResponse(
                graphId,
                respuesta,
                error,
                resultado.getData()
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            log.error("Error ejecutando grafo '{}'", graphId, e);
            return ResponseEntity.internalServerError().body(Map.of("error", e.getMessage()));
        }
    }

    // ─── 8. Eliminar un grafo ─────────────────────────────────────────────────

    @DeleteMapping("/{graphId}")
    public ResponseEntity<?> deleteGraph(@PathVariable String graphId) {
        try {
            registry.get(graphId); // valida que exista
            registry.delete(graphId);
            return ResponseEntity.ok(Map.of(
                "message", "Grafo eliminado",
                "graphId", graphId
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
