package com.accenture.langgraph.tools;

import com.accenture.langgraph.agent.WeatherAgent;
import com.accenture.langgraph.core.SharkNode;
import com.accenture.langgraph.core.SharkState;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Tool: extrae la localidad de un texto libre usando el WeatherAgent (Ollama).
 * Nombre del bean: "extraerLocalidad"
 * Input  state key: "input"        <- texto libre del usuario
 * Output state key: "locationName" <- nombre del lugar extraido
 */
@Component("extraerLocalidad")
public class ExtraerLocalidadNode implements SharkNode {

    private static final Logger log = LoggerFactory.getLogger(ExtraerLocalidadNode.class);

    private final WeatherAgent weatherAgent;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ExtraerLocalidadNode(WeatherAgent weatherAgent) {
        this.weatherAgent = weatherAgent;
    }

    @Override
    public SharkState process(SharkState state) {
        log.info("[extraerLocalidad] Consultando LLM...");
        state = weatherAgent.process(state);

        String llmResponse = state.get("lastResponse", String.class);
        log.info("[extraerLocalidad] LLM respondio: {}", llmResponse);

        try {
            String json = limpiarJson(llmResponse);
            JsonNode node = objectMapper.readTree(json);
            String location = node.get("location").asText();

            if ("desconocido".equalsIgnoreCase(location)) {
                state.put("error", "No se pudo identificar ninguna localidad en el texto.");
                state.setFinished(true);
                return state;
            }

            if (!location.contains(",")) {
                location = location + ", Argentina";
                log.info("[extraerLocalidad] Pais no detectado, asumiendo Argentina: {}", location);
            }

            state.put("locationName", location);
            log.info("[extraerLocalidad] Localidad extraida: {}", location);

        } catch (Exception e) {
            log.error("[extraerLocalidad] Error parseando JSON del LLM: {}", llmResponse, e);
            state.put("error", "El LLM no devolvio un JSON valido: " + llmResponse);
            state.setFinished(true);
        }

        return state;
    }

    private String limpiarJson(String raw) {
        if (raw == null) return "{}";
        String cleaned = raw.trim()
            .replaceAll("```json\\s*", "")
            .replaceAll("```\\s*", "");
        int start = cleaned.indexOf('{');
        int end   = cleaned.lastIndexOf('}');
        return (start >= 0 && end > start) ? cleaned.substring(start, end + 1) : cleaned;
    }
}
