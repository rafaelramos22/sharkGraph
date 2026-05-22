package com.accenture.langgraph.workflow;

import com.accenture.langgraph.core.SharkState;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Interfaz principal del workflow.
 * Define las tres modalidades de ejecución: completa, stream y asíncrona.
 */
public interface SharkWorkflow {

    /**
     * Ejecuta el workflow de forma síncrona y retorna el estado final.
     */
    SharkState run(SharkState initialState);

    /**
     * Ejecuta el workflow de forma secuencial y retorna una lista con
     * una snapshot del estado después de cada nodo ejecutado.
     */
    List<SharkState> stream(SharkState initialState);

    /**
     * Ejecuta el workflow de forma asíncrona usando CompletableFuture.
     */
    CompletableFuture<SharkState> runAsync(SharkState initialState);
}
