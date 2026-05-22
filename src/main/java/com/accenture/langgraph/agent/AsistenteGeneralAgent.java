package com.accenture.langgraph.agent;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;

/**
 * Agente de proposito general: asistente en español con memoria conversacional.
 * Extiende SpringAIAgent para heredar la logica de memoria y llamada al LLM.
 */
@Component
public class AsistenteGeneralAgent extends SpringAIAgent {

    public AsistenteGeneralAgent(ChatClient.Builder builder) {
        super(builder,
            """
            Eres un asistente inteligente y util. Responde siempre en español.
            Eres conciso pero completo en tus respuestas.
            Recuerda el contexto de la conversacion y haz referencia a el cuando sea relevante.
            """);
    }
}
