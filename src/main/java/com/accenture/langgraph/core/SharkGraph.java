package com.accenture.langgraph.core;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Registro central del grafo.
 * Gestiona nodos, edges simples y edges condicionales.
 */
public class SharkGraph {

    public static final String START = "__START__";
    public static final String END   = "__END__";

    private String entryPoint;

    private final Map<String, SharkNode>       nodes            = new LinkedHashMap<>();
    private final Map<String, String>          edges            = new LinkedHashMap<>();
    private final Map<String, ConditionalEdge> conditionalEdges = new LinkedHashMap<>();

    // ─── Registro de nodos ────────────────────────────────────────────────────

    public SharkGraph addNode(String name, SharkNode node) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("El nombre del nodo no puede estar vacío");
        if (node == null) throw new IllegalArgumentException("El nodo no puede ser null");
        nodes.put(name, node);
        return this;
    }

    // ─── Registro de edges ────────────────────────────────────────────────────

    public SharkGraph addEdge(String from, String to) {
        edges.put(from, to);
        // Si el edge viene desde START, setear el entry point automaticamente
        // igual que hace LangGraph en Python con graph.add_edge(START, "nodo")
        if (START.equals(from)) {
            this.entryPoint = to;
        }
        return this;
    }

    public SharkGraph addConditionalEdge(String from, ConditionalEdge condition) {
        conditionalEdges.put(from, condition);
        return this;
    }

    // ─── Entry point ──────────────────────────────────────────────────────────

    public SharkGraph setEntryPoint(String nodeName) {
        this.entryPoint = nodeName;
        edges.put(START, nodeName);
        return this;
    }

    // ─── Resolución del siguiente nodo ────────────────────────────────────────

    public String resolveNext(String currentNode, SharkState state) {
        // Primero busca conditional edge
        if (conditionalEdges.containsKey(currentNode)) {
            return conditionalEdges.get(currentNode).evaluate(state);
        }
        // Luego edge simple
        if (edges.containsKey(currentNode)) {
            return edges.get(currentNode);
        }
        return END;
    }

    // ─── Getters ──────────────────────────────────────────────────────────────

    public SharkNode getNode(String name) {
        SharkNode node = nodes.get(name);
        if (node == null) throw new IllegalStateException("Nodo no encontrado: " + name);
        return node;
    }

    public String getEntryPoint() {
        if (entryPoint == null) throw new IllegalStateException("El entry point no ha sido definido. Llama a setEntryPoint()");
        return entryPoint;
    }

    public String getEntryPointSafe() {
        return entryPoint; // retorna null si no fue definido, sin lanzar excepcion
    }

    public Map<String, SharkNode> getNodes() {
        return nodes;
    }

    public Map<String, String> getEdges() {
        return edges;
    }

    public boolean hasNode(String name) {
        return nodes.containsKey(name);
    }
}
