package com.accenture.langgraph.api;

import com.accenture.langgraph.core.SharkGraph;
import com.accenture.langgraph.core.SharkNode;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registry central que almacena todos los SharkGraph creados por API.
 * Cada grafo tiene un nombre unico (graphId).
 *
 * Tambien es responsable de resolver los nodos por nombre de bean de Spring,
 * lo que permite referenciar cualquier @Component que implemente SharkNode.
 */
@Component
public class SharkGraphRegistry {

    private final Map<String, SharkGraph> graphs = new ConcurrentHashMap<>();
    private final ApplicationContext applicationContext;

    public SharkGraphRegistry(ApplicationContext applicationContext) {
        this.applicationContext = applicationContext;
    }

    // ─── Gestion de grafos ────────────────────────────────────────────────────

    public SharkGraph create(String graphId) {
        if (graphs.containsKey(graphId)) {
            throw new IllegalArgumentException("Ya existe un grafo con el nombre: " + graphId);
        }
        SharkGraph graph = new SharkGraph();
        graphs.put(graphId, graph);
        return graph;
    }

    public SharkGraph get(String graphId) {
        return Optional.ofNullable(graphs.get(graphId))
            .orElseThrow(() -> new IllegalArgumentException("No existe ningun grafo con el nombre: " + graphId));
    }

    public boolean exists(String graphId) {
        return graphs.containsKey(graphId);
    }

    public Set<String> listGraphIds() {
        return graphs.keySet();
    }

    public void delete(String graphId) {
        graphs.remove(graphId);
    }

    // ─── Resolucion de nodos por nombre de bean ───────────────────────────────

    /**
     * Busca un SharkNode registrado como @Component de Spring por su nombre de bean.
     * Permite referenciar cualquier tool por nombre desde la API.
     *
     * Ejemplo: resolveNode("obtenerCoordenadas") -> ObtenerCoordenadasNode bean
     */
    public SharkNode resolveNode(String beanName) {
        try {
            return applicationContext.getBean(beanName, SharkNode.class);
        } catch (Exception e) {
            throw new IllegalArgumentException(
                "No se encontro ningun SharkNode con el nombre de bean: '" + beanName + "'. " +
                "Asegurate de que la clase tenga @Component(\"" + beanName + "\") y implemente SharkNode."
            );
        }
    }

    /**
     * Lista todos los beans de Spring que implementan SharkNode (las tools disponibles).
     */
    public Set<String> listAvailableNodes() {
        return applicationContext.getBeansOfType(SharkNode.class).keySet();
    }
}
