package com.accenture.langgraph.agent;

import com.accenture.langgraph.core.SharkState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;

import java.util.ArrayList;
import java.util.List;

/**
 * Implementación base de un agente que usa Spring AI para consultar un LLM.
 * Incluye soporte de memoria: envía el historial completo en cada llamada.
 *
 * Para crear un agente concreto, extender esta clase y proveer el system prompt:
 *
 * <pre>
 * {@code
 * @Component
 * public class MiAgente extends SpringAIAgent {
 *     public MiAgente(ChatClient.Builder builder) {
 *         super(builder, "Eres un asistente experto en Java.");
 *     }
 * }
 * }
 * </pre>
 */
public abstract class SpringAIAgent implements SharkAgent {

    private static final Logger log = LoggerFactory.getLogger(SpringAIAgent.class);

    private static final String INPUT_KEY    = "input";
    private static final String RESPONSE_KEY = "lastResponse";

    private final ChatClient chatClient;
    private final String systemPrompt;

    protected SpringAIAgent(ChatClient.Builder builder, String systemPrompt) {
        this.systemPrompt = systemPrompt;
        this.chatClient   = builder.build();
    }

    @Override
    public String getSystemPrompt() {
        return systemPrompt;
    }

    /**
     * Lógica central del nodo: lee el input del estado, consulta el LLM con
     * el historial completo y actualiza el estado con la respuesta.
     */
    @Override
    public SharkState process(SharkState state) {
        String userInput = state.get(INPUT_KEY, String.class);
        if (userInput == null || userInput.isBlank()) {
            log.warn("El campo '{}' está vacío en el estado. El agente no realizará la consulta.", INPUT_KEY);
            return state;
        }

        log.info("[{}] Consultando LLM con historial de {} mensajes", getClass().getSimpleName(), state.getMessageHistory().size());

        String response = invoke(userInput, state.getMessageHistory());

        // Actualizar historial (memoria)
        state.addMessage(new UserMessage(userInput));
        state.addMessage(new AssistantMessage(response));
        state.put(RESPONSE_KEY, response);

        log.info("[{}] Respuesta recibida: {}...", getClass().getSimpleName(),
            response.length() > 80 ? response.substring(0, 80) : response);

        return state;
    }

    /**
     * Llama al LLM con el historial completo de mensajes + el nuevo mensaje del usuario.
     */
    @Override
    public String invoke(String userMessage, List<Message> history) {
        List<Message> messages = new ArrayList<>();

        // System prompt como primer mensaje
        messages.add(new SystemMessage(systemPrompt));

        // Historial previo (memoria)
        messages.addAll(history);

        // Nuevo mensaje del usuario
        messages.add(new UserMessage(userMessage));

        return chatClient.prompt()
            .messages(messages)
            .call()
            .content();
    }
}
