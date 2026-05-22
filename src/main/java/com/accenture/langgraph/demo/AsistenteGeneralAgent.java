package com.accenture.langgraph.demo;

import com.accenture.langgraph.agent.SpringAIAgent;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;

/**
 * Agente de demostración: asistente general en español.
 * Extiende SpringAIAgent para heredar la lógica de memoria y llamada al LLM.
 */
@Component
public class AsistenteGeneralAgent extends SpringAIAgent {

    public AsistenteGeneralAgent(ChatClient.Builder builder) {
        super(builder,
            """
            Eres un asistente inteligente y útil. Responde siempre en español.
            Eres conciso pero completo en tus respuestas.
            Recuerda el contexto de la conversación y haz referencia a él cuando sea relevante.
            """);
    }
}
