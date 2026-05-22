package com.accenture.langgraph.weather;

import com.accenture.langgraph.core.SharkNode;
import com.accenture.langgraph.core.SharkState;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Tool: consulta Open-Meteo para obtener temperatura actual dado lat/lon.
 * Nombre del bean: "obtenerTemperatura"
 * Input  state keys: "lat", "lon", "displayName"
 * Output state key:  "respuestaFinal"
 */
@Component("obtenerTemperatura")
public class ObtenerTemperaturaNode implements SharkNode {

    private static final Logger log = LoggerFactory.getLogger(ObtenerTemperaturaNode.class);
    private static final String OPEN_METEO_URL = "https://api.open-meteo.com/v1/forecast";

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ObtenerTemperaturaNode(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    @Override
    public SharkState process(SharkState state) {
        double lat = (double) state.get("lat");
        double lon = (double) state.get("lon");
        log.info("[obtenerTemperatura] Consultando para lat={}, lon={}", lat, lon);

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

            state.put("temperatura", temperatura);
            state.put("viento",      viento);
            state.put("weatherCode", weatherCode);

            String displayName = state.get("displayName", String.class);
            String respuesta = String.format(
                "Temperatura en %s: %.1f°C | Viento: %.1f km/h | Condicion: %s | Hora: %s",
                displayName, temperatura, viento, describirClima(weatherCode), tiempo
            );

            state.put("respuestaFinal", respuesta);
            log.info("[obtenerTemperatura] {}", respuesta);

        } catch (Exception e) {
            log.error("[obtenerTemperatura] Error llamando a Open-Meteo", e);
            state.put("error", "Error obteniendo temperatura: " + e.getMessage());
            state.setFinished(true);
        }

        return state;
    }

    private String describirClima(int code) {
        return switch (code) {
            case 0          -> "Cielo despejado";
            case 1, 2, 3    -> "Parcialmente nublado";
            case 45, 48     -> "Niebla";
            case 51, 53, 55 -> "Llovizna";
            case 61, 63, 65 -> "Lluvia";
            case 71, 73, 75 -> "Nieve";
            case 80, 81, 82 -> "Chubascos";
            case 95         -> "Tormenta";
            case 96, 99     -> "Tormenta con granizo";
            default         -> "Codigo " + code;
        };
    }
}
