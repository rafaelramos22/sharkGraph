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

/**
 * Tool: consulta Nominatim para obtener lat/lng de una localidad.
 * Nombre del bean: "obtenerCoordenadas"
 * Input  state key: "locationName" <- nombre del lugar
 * Output state key: "lat", "lon", "displayName"
 */
@Component("obtenerCoordenadas")
public class ObtenerCoordenadasNode implements SharkNode {

    private static final Logger log = LoggerFactory.getLogger(ObtenerCoordenadasNode.class);
    private static final String NOMINATIM_URL = "https://nominatim.openstreetmap.org/search";

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ObtenerCoordenadasNode(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    @Override
    public SharkState process(SharkState state) {
        String locationName = state.get("locationName", String.class);
        log.info("[obtenerCoordenadas] Buscando coordenadas para: {}", locationName);

        try {
            String encoded = java.net.URLEncoder
                .encode(locationName, java.nio.charset.StandardCharsets.UTF_8)
                .replace("+", "%20");
            String urlStr = NOMINATIM_URL + "?q=" + encoded + "&format=json&limit=1";
            log.info("[obtenerCoordenadas] URL: {}", urlStr);

            HttpHeaders headers = new HttpHeaders();
            headers.set("User-Agent", "SharkGraph/1.0");

            ResponseEntity<String> response = restTemplate.exchange(
                java.net.URI.create(urlStr), HttpMethod.GET, new HttpEntity<>(headers), String.class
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
            log.info("[obtenerCoordenadas] lat={}, lon={} | {}", lat, lon, displayName);

        } catch (Exception e) {
            log.error("[obtenerCoordenadas] Error llamando a Nominatim", e);
            state.put("error", "Error obteniendo coordenadas: " + e.getMessage());
            state.setFinished(true);
        }

        return state;
    }
}
