package com.accenture.langgraph.agent;

import com.accenture.langgraph.core.SharkNode;
import org.springframework.ai.chat.messages.Message;

import java.util.List;

/**
 * Interfaz base para agentes que usan un LLM.
 * Extiende SharkNode para poder ser usado directamente en el grafo.
 */
public interface SharkAgent extends SharkNode {

    /**
     * System prompt que define el comportamiento del agente.
     */
    String getSystemPrompt();

    /**
     * Invoca al LLM con el mensaje del usuario y el historial previo.
     *
     * @param userMessage mensaje actual del usuario
     * @param history     historial de mensajes previos (memoria)
     * @return respuesta del LLM
     */
    String invoke(String userMessage, List<Message> history);
}
