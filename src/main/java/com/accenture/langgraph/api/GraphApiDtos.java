package com.accenture.langgraph.api;

/**
 * DTOs para la API de SharkGraph.
 */
public class GraphApiDtos {

    // ─── Requests ─────────────────────────────────────────────────────────────

    public record CreateGraphRequest(
        String graphId   // nombre unico del grafo
    ) {}

    public record AddNodeRequest(
        String nodeName, // nombre logico del nodo dentro del grafo
        String beanName  // nombre del @Component de Spring que implementa SharkNode
    ) {}

    public record AddEdgeRequest(
        String from,     // nombre del nodo origen  (o "__START__")
        String to        // nombre del nodo destino (o "__END__")
    ) {}

    public record RunGraphRequest(
        String input     // texto de entrada que se pone en state.put("input", ...)
    ) {}

    // ─── Responses ────────────────────────────────────────────────────────────

    public record GraphInfoResponse(
        String graphId,
        java.util.Set<String> nodes,
        java.util.Map<String, String> edges,
        String entryPoint
    ) {}

    public record RunGraphResponse(
        String graphId,
        String respuesta,
        String error,
        java.util.Map<String, Object> state
    ) {}
}
