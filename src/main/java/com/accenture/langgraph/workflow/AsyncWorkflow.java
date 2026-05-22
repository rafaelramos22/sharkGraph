package com.accenture.langgraph.workflow;

import com.accenture.langgraph.core.SharkGraph;
import com.accenture.langgraph.core.SharkNode;
import com.accenture.langgraph.core.SharkState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ForkJoinPool;

/**
 * Implementación asíncrona del workflow usando CompletableFuture.
 * La ejecución de cada nodo se encadena de forma no bloqueante.
 */
public class AsyncWorkflow implements SharkWorkflow {

    private static final Logger log = LoggerFactory.getLogger(AsyncWorkflow.class);

    private final SharkGraph graph;
    private final Executor executor;

    public AsyncWorkflow(SharkGraph graph) {
        this.graph = graph;
        this.executor = ForkJoinPool.commonPool();
    }

    public AsyncWorkflow(SharkGraph graph, Executor executor) {
        this.graph = graph;
        this.executor = executor;
    }

    @Override
    public SharkState run(SharkState initialState) {
        return runAsync(initialState).join();
    }

    @Override
    public List<SharkState> stream(SharkState initialState) {
        // En modo async, stream retorna snapshots al completar cada nodo
        List<SharkState> snapshots = new ArrayList<>();
        SharkState state = initialState;
        String currentNode = graph.getEntryPoint();

        while (!SharkGraph.END.equals(currentNode) && !state.isFinished()) {
            final String nodeToRun = currentNode;
            final SharkState currentState = state;

            state = CompletableFuture
                .supplyAsync(() -> {
                    log.info("  → [Async Stream] Ejecutando nodo: {}", nodeToRun);
                    SharkNode node = graph.getNode(nodeToRun);
                    return node.process(currentState);
                }, executor)
                .join();

            state.put("_currentNode", nodeToRun);
            snapshots.add(state.copy());
            currentNode = graph.resolveNext(nodeToRun, state);
        }

        return snapshots;
    }

    @Override
    public CompletableFuture<SharkState> runAsync(SharkState initialState) {
        log.info("▶ Iniciando workflow asíncrono. Entry point: {}", graph.getEntryPoint());

        return executeNodeAsync(graph.getEntryPoint(), initialState);
    }

    private CompletableFuture<SharkState> executeNodeAsync(String nodeName, SharkState state) {
        if (SharkGraph.END.equals(nodeName) || state.isFinished()) {
            log.info("✅ Workflow asíncrono finalizado.");
            return CompletableFuture.completedFuture(state);
        }

        log.info("  → [Async] Ejecutando nodo: {}", nodeName);
        SharkNode node = graph.getNode(nodeName);

        return CompletableFuture
            .supplyAsync(() -> node.process(state), executor)
            .thenCompose(newState -> {
                newState.put("_currentNode", nodeName);
                String next = graph.resolveNext(nodeName, newState);
                log.info("  → [Async] Siguiente nodo: {}", next);
                return executeNodeAsync(next, newState);
            });
    }
}
