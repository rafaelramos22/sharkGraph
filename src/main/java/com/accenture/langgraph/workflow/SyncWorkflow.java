package com.accenture.langgraph.workflow;

import com.accenture.langgraph.core.SharkGraph;
import com.accenture.langgraph.core.SharkNode;
import com.accenture.langgraph.core.SharkState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Implementación síncrona del workflow.
 * Ejecuta nodo por nodo de forma bloqueante en el hilo actual.
 */
public class SyncWorkflow implements SharkWorkflow {

    private static final Logger log = LoggerFactory.getLogger(SyncWorkflow.class);

    private final SharkGraph graph;

    public SyncWorkflow(SharkGraph graph) {
        this.graph = graph;
    }

    @Override
    public SharkState run(SharkState initialState) {
        log.info("▶ Iniciando workflow síncrono. Entry point: {}", graph.getEntryPoint());
        SharkState state = initialState;
        String currentNode = graph.getEntryPoint();

        while (!SharkGraph.END.equals(currentNode) && !state.isFinished()) {
            log.info("  → Ejecutando nodo: {}", currentNode);
            SharkNode node = graph.getNode(currentNode);
            state = node.process(state);
            state.put("_currentNode", currentNode);
            currentNode = graph.resolveNext(currentNode, state);
            log.info("  → Siguiente nodo resuelto: {}", currentNode);
        }

        log.info("✅ Workflow finalizado.");
        return state;
    }

    @Override
    public List<SharkState> stream(SharkState initialState) {
        log.info("▶ Iniciando workflow en modo stream. Entry point: {}", graph.getEntryPoint());
        List<SharkState> snapshots = new ArrayList<>();
        SharkState state = initialState;
        String currentNode = graph.getEntryPoint();

        while (!SharkGraph.END.equals(currentNode) && !state.isFinished()) {
            log.info("  → Ejecutando nodo (stream): {}", currentNode);
            SharkNode node = graph.getNode(currentNode);
            state = node.process(state);
            state.put("_currentNode", currentNode);
            snapshots.add(state.copy()); // snapshot del estado en este paso
            currentNode = graph.resolveNext(currentNode, state);
        }

        log.info("✅ Stream finalizado. Pasos: {}", snapshots.size());
        return snapshots;
    }

    @Override
    public CompletableFuture<SharkState> runAsync(SharkState initialState) {
        return CompletableFuture.supplyAsync(() -> run(initialState));
    }
}
