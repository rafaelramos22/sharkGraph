package com.accenture.langgraph.core;

/**
 * Interfaz funcional que representa un nodo del grafo.
 * Cada nodo recibe el estado actual, lo procesa y devuelve el estado modificado.
 */
@FunctionalInterface
public interface SharkNode {
    SharkState process(SharkState state);
}
