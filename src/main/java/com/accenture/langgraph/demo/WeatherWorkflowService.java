package com.accenture.langgraph.demo;

import com.accenture.langgraph.core.SharkGraph;
import com.accenture.langgraph.core.SharkState;
import com.accenture.langgraph.tools.ExtraerLocalidadNode;
import com.accenture.langgraph.tools.ObtenerCoordenadasNode;
import com.accenture.langgraph.tools.ObtenerTemperaturaNode;
import com.accenture.langgraph.workflow.SyncWorkflow;
import org.springframework.stereotype.Service;

/**
 * Servicio de demo que orquesta el workflow de temperatura con 3 nodos:
 *
 *  [START]
 *    |
 *    v
 * [extraerLocalidad]   <- Tool (LLM): extrae nombre de lugar del texto libre
 *    |
 *    v
 * [obtenerCoordenadas] <- Tool (Nominatim API): localidad -> lat/lng
 *    |
 *    v
 * [obtenerTemperatura] <- Tool (Open-Meteo API): lat/lng -> temperatura actual
 *    |
 *    v
 *  [END]
 */
@Service
public class WeatherWorkflowService {


    private final ExtraerLocalidadNode   extraerLocalidadNode;
    private final ObtenerCoordenadasNode obtenerCoordenadasNode;
    private final ObtenerTemperaturaNode obtenerTemperaturaNode;

    public WeatherWorkflowService(ExtraerLocalidadNode extraerLocalidadNode,
                                  ObtenerCoordenadasNode obtenerCoordenadasNode,
                                  ObtenerTemperaturaNode obtenerTemperaturaNode) {
        this.extraerLocalidadNode   = extraerLocalidadNode;
        this.obtenerCoordenadasNode = obtenerCoordenadasNode;
        this.obtenerTemperaturaNode = obtenerTemperaturaNode;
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

        graph.addNode("extraerLocalidad",   extraerLocalidadNode);
        graph.addNode("obtenerCoordenadas", obtenerCoordenadasNode);
        graph.addNode("obtenerTemperatura", obtenerTemperaturaNode);

        graph.addEdge(SharkGraph.START,      "extraerLocalidad");
        graph.addEdge("extraerLocalidad",    "obtenerCoordenadas");
        graph.addEdge("obtenerCoordenadas",  "obtenerTemperatura");
        graph.addEdge("obtenerTemperatura",  SharkGraph.END);

        return graph;
    }
}
