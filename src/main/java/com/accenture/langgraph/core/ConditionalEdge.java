package com.accenture.langgraph.core;

/**
 * Interfaz funcional que representa una arista condicional del grafo.
 * Evalúa el estado actual y devuelve el nombre del siguiente nodo a ejecutar.
 */
@FunctionalInterface
public interface ConditionalEdge {
    String evaluate(SharkState state);
}
