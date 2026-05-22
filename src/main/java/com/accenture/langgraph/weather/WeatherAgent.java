package com.accenture.langgraph.weather;

import com.accenture.langgraph.agent.SpringAIAgent;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;

/**
 * Agente LLM que extrae la localidad de un texto libre del usuario.
 * Devuelve estrictamente un JSON con la estructura: {"location": "NombreLugar"}
 */
@Component
public class WeatherAgent extends SpringAIAgent {

    public WeatherAgent(ChatClient.Builder builder) {
        super(builder,
            """
            Eres un extractor de ubicaciones geograficas. Tu unica tarea es analizar
            el texto del usuario e identificar la ciudad, provincia, localidad o pais mencionado.
            
            Debes responder UNICAMENTE con un JSON valido en este formato exacto, sin texto adicional,
            sin explicaciones, sin markdown, sin bloques de codigo:
            {"location": "NombreLugar"}
            
            Ejemplos:
            - Usuario: "dame la temperatura de jujuy"       -> {"location": "Jujuy, Argentina"}
            - Usuario: "como esta el clima en buenos aires"  -> {"location": "Buenos Aires, Argentina"}
            - Usuario: "temperatura en madrid"               -> {"location": "Madrid, España"}
            - Usuario: "hace frio en cordoba?"               -> {"location": "Cordoba, Argentina"}
            
            Si no encuentras ninguna ubicacion en el texto, responde:
            {"location": "desconocido"}
            """);
    }
}
