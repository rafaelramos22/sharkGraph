package com.accenture.langgraph.weather;

import com.accenture.langgraph.core.SharkGraph;
import com.accenture.langgraph.core.SharkState;
import com.accenture.langgraph.workflow.SyncWorkflow;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Workflow de temperatura que orquesta 3 nodos:
 *
 *  [START]
 *    |
 *    v
 * [extraerLocalidad]  <- LLM (Ollama): extrae nombre de lugar del texto libre
 *    |
 *    v
 * [obtenerCoordenadas] <- API Nominatim: localidad -> lat/lng
 *    |
 *    v
 * [obtenerTemperatura] <- API Open-Meteo: lat/lng -> temperatura actual
 *    |
 *    v
 *  [END]
 */
@Service
public class WeatherWorkflowService {

    private static final Logger log = LoggerFactory.getLogger(WeatherWorkflowService.class);

    private static final String NOMINATIM_URL  = "https://nominatim.openstreetmap.org/search";
    private static final String OPEN_METEO_URL = "https://api.open-meteo.com/v1/forecast";

    private final WeatherAgent  weatherAgent;
    private final RestTemplate  restTemplate;
    private final ObjectMapper  objectMapper;

    public WeatherWorkflowService(WeatherAgent weatherAgent, RestTemplate restTemplate) {
        this.weatherAgent = weatherAgent;
        this.restTemplate = restTemplate;
        this.objectMapper = new ObjectMapper();
    }

    // ─── API publica del servicio ─────────────────────────────────────────────

    public String consultarTemperatura(String preguntaUsuario) {
        SharkGraph graph = buildGraph();

        SharkState estadoInicial = new SharkState();
        estadoInicial.put("input", preguntaUsuario);

        SharkState resultado = new SyncWorkflow(graph).run(estadoInicial);

        String respuesta = resultado.get("respuestaFinal", String.class);
        String error     = resultado.get("error", String.class);

        return error != null ? "Error: " + error : respuesta;
    }

    // ─── Construccion del grafo ───────────────────────────────────────────────

    private SharkGraph buildGraph() {
        SharkGraph graph = new SharkGraph();

        // Nodo 1: LLM extrae la localidad del texto libre
        graph.addNode("extraerLocalidad", state -> {
            log.info("[Nodo 1] Consultando LLM para extraer localidad...");
            // Delega al WeatherAgent (llama a Ollama)
            state = weatherAgent.process(state);

            String llmResponse = state.get("lastResponse", String.class);
            log.info("[Nodo 1] LLM respondio: {}", llmResponse);

            // Parsear el JSON que devuelve el LLM: {"location": "Jujuy, Argentina"}
            try {
                // Limpiar posible markdown del LLM (```json ... ```)
                String json = limpiarJson(llmResponse);
                JsonNode node = objectMapper.readTree(json);
                String location = node.get("location").asText();

                if ("desconocido".equalsIgnoreCase(location)) {
                    state.put("error", "No se pudo identificar ninguna localidad en el texto.");
                    state.setFinished(true);
                    return state;
                }

                // Fallback: si el LLM no incluyo pais, asumir Argentina por defecto
                // Esto protege contra alucinaciones del modelo pequeño (llama3.2:1b)
                if (!location.contains(",")) {
                    location = location + ", Argentina";
                    log.info("[Nodo 1] Pais no detectado, asumiendo Argentina: {}", location);
                }

                state.put("locationName", location);
                log.info("[Nodo 1] Localidad extraida: {}", location);

            } catch (Exception e) {
                log.error("[Nodo 1] Error parseando respuesta del LLM: {}", llmResponse, e);
                state.put("error", "El LLM no devolvio un JSON valido. Respuesta: " + llmResponse);
                state.setFinished(true);
            }

            return state;
        });

        // Nodo 2: Llama a Nominatim para obtener lat/lng
        graph.addNode("obtenerCoordenadas", state -> {
            String locationName = state.get("locationName", String.class);
            log.info("[Nodo 2] Buscando coordenadas para: {}", locationName);

            try {
                String encoded = java.net.URLEncoder.encode(locationName, java.nio.charset.StandardCharsets.UTF_8)
                    .replace("+", "%20"); // Nominatim requiere %20 en lugar de + para los espacios
                String url = NOMINATIM_URL + "?q=" + encoded + "&format=json&limit=1";
                log.info("[Nodo 2] URL Nominatim: {}", url);
                HttpHeaders headers = new HttpHeaders();
                headers.set("User-Agent", "SharkGraph/1.0");

                ResponseEntity<String> response = restTemplate.exchange(
                    java.net.URI.create(url), HttpMethod.GET, new HttpEntity<>(headers), String.class
                );

                JsonNode results = objectMapper.readTree(response.getBody());

                if (results.isEmpty()) {
                    state.put("error", "No se encontraron coordenadas para: " + locationName);
                    state.setFinished(true);
                    return state;
                }

                JsonNode primero = results.get(0);
                double lat = primero.get("lat").asDouble();
                double lon = primero.get("lon").asDouble();
                String displayName = primero.get("display_name").asText();

                state.put("lat", lat);
                state.put("lon", lon);
                state.put("displayName", displayName);
                log.info("[Nodo 2] Coordenadas encontradas: lat={}, lon={} | {}", lat, lon, displayName);

            } catch (Exception e) {
                log.error("[Nodo 2] Error llamando a Nominatim", e);
                state.put("error", "Error obteniendo coordenadas: " + e.getMessage());
                state.setFinished(true);
            }

            return state;
        });

        // Nodo 3: Llama a Open-Meteo para obtener la temperatura
        graph.addNode("obtenerTemperatura", state -> {
            double lat = (double) state.get("lat");
            double lon = (double) state.get("lon");
            log.info("[Nodo 3] Consultando temperatura para lat={}, lon={}", lat, lon);

            try {
                String url = UriComponentsBuilder.fromHttpUrl(OPEN_METEO_URL)
                    .queryParam("latitude", lat)
                    .queryParam("longitude", lon)
                    .queryParam("current", "temperature_2m,windspeed_10m,weathercode")
                    .toUriString();

                ResponseEntity<String> response = restTemplate.exchange(
                    url, HttpMethod.GET, new HttpEntity<>(new HttpHeaders()), String.class
                );

                JsonNode body    = objectMapper.readTree(response.getBody());
                JsonNode current = body.get("current");

                double temperatura = current.get("temperature_2m").asDouble();
                double viento      = current.get("windspeed_10m").asDouble();
                int    weatherCode = current.get("weathercode").asInt();
                String tiempo      = current.get("time").asText();

                state.put("temperatura",  temperatura);
                state.put("viento",       viento);
                state.put("weatherCode",  weatherCode);

                // Armar respuesta final legible
                String displayName = state.get("displayName", String.class);
                String respuesta = String.format(
                    "Temperatura en %s: %.1f°C | Viento: %.1f km/h | Condicion: %s | Hora: %s",
                    displayName, temperatura, viento, describirClima(weatherCode), tiempo
                );

                state.put("respuestaFinal", respuesta);
                log.info("[Nodo 3] {}", respuesta);

            } catch (Exception e) {
                log.error("[Nodo 3] Error llamando a Open-Meteo", e);
                state.put("error", "Error obteniendo temperatura: " + e.getMessage());
                state.setFinished(true);
            }

            return state;
        });

        // Definir el flujo: START -> nodo1 -> nodo2 -> nodo3 -> END
        graph.addEdge(SharkGraph.START,      "extraerLocalidad");
        graph.addEdge("extraerLocalidad",    "obtenerCoordenadas");
        graph.addEdge("obtenerCoordenadas",  "obtenerTemperatura");
        graph.addEdge("obtenerTemperatura",  SharkGraph.END);

        return graph;
    }

    // ─── Helpers ──────────────────────────────────────────────────────────────

    /**
     * Limpia el JSON que devuelve el LLM: elimina bloques markdown si los hay.
     * Ejemplo: ```json\n{"location": "Jujuy"}\n``` -> {"location": "Jujuy"}
     */
    private String limpiarJson(String raw) {
        if (raw == null) return "{}";
        String cleaned = raw.trim()
            .replaceAll("```json\\s*", "")
            .replaceAll("```\\s*", "");
        int start = cleaned.indexOf('{');
        int end   = cleaned.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return cleaned.substring(start, end + 1);
        }
        return cleaned;
    }

    /**
     * Convierte el codigo WMO de clima a una descripcion legible.
     * https://open-meteo.com/en/docs#weathervariables
     */
    private String describirClima(int code) {
        return switch (code) {
            case 0            -> "Cielo despejado";
            case 1, 2, 3      -> "Parcialmente nublado";
            case 45, 48       -> "Niebla";
            case 51, 53, 55   -> "Llovizna";
            case 61, 63, 65   -> "Lluvia";
            case 71, 73, 75   -> "Nieve";
            case 80, 81, 82   -> "Chubascos";
            case 95           -> "Tormenta";
            case 96, 99       -> "Tormenta con granizo";
            default           -> "Codigo " + code;
        };
    }
}
