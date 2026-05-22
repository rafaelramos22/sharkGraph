package com.accenture.langgraph.memory;

import com.accenture.langgraph.core.SharkState;

import java.util.Optional;

/**
 * Interfaz para persistir el estado del workflow entre sesiones.
 * Permite que los agentes "recuerden" conversaciones previas.
 */
public interface StateStore {

    /**
     * Persiste el estado asociado a una sesión.
     *
     * @param sessionId identificador único de la sesión/conversación
     * @param state     estado a persistir
     */
    void save(String sessionId, SharkState state);

    /**
     * Recupera el estado de una sesión.
     *
     * @param sessionId identificador único de la sesión
     * @return Optional con el estado, vacío si no existe
     */
    Optional<SharkState> load(String sessionId);

    /**
     * Elimina el estado de una sesión.
     *
     * @param sessionId identificador único de la sesión
     */
    void delete(String sessionId);

    /**
     * Verifica si existe estado para la sesión dada.
     */
    boolean exists(String sessionId);
}
