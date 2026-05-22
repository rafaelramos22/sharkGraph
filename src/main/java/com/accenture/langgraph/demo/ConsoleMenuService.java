package com.accenture.langgraph.demo;

import com.accenture.langgraph.memory.InMemoryStateStore;
// WeatherWorkflowService esta en el mismo paquete demo, no requiere import
import org.springframework.stereotype.Service;

import java.util.Scanner;
import java.util.UUID;

@Service
public class ConsoleMenuService {

    private static final String RESET  = "\u001B[0m";
    private static final String CYAN   = "\u001B[36m";
    private static final String GREEN  = "\u001B[32m";
    private static final String YELLOW = "\u001B[33m";
    private static final String RED    = "\u001B[31m";
    private static final String BOLD   = "\u001B[1m";

    private final DemoWorkflowService  demoService;
    private final WeatherWorkflowService weatherService;
    private final InMemoryStateStore   stateStore;
    private final Scanner              scanner = new Scanner(System.in);

    public ConsoleMenuService(DemoWorkflowService demoService,
                              WeatherWorkflowService weatherService,
                              InMemoryStateStore stateStore) {
        this.demoService     = demoService;
        this.weatherService  = weatherService;
        this.stateStore      = stateStore;
    }

    // ─── Menu principal ───────────────────────────────────────────────────────

    public void start() {
        printWelcome(); // mensaje visible al arrancar/conectarse
        boolean running = true;
        while (running) {
            printMenu();
            String opcion = scanner.nextLine().trim();
            System.out.println();

            if (opcion.isBlank()) continue; // ENTER vacio = reimprime el menu

            switch (opcion) {
                case "1" -> runDemo1();
                case "2" -> runDemo2();
                case "3" -> runDemo3();
                case "4" -> runDemo4();
                case "5" -> runDemo5();
                case "6" -> runChat();
                case "7" -> runWeatherChat();
                case "0" -> {
                    print(CYAN, "Hasta luego!");
                    running = false;
                }
                default  -> print(RED, "Opcion invalida. Intenta de nuevo.");
            }
            if (running) {
                System.out.println();
                print(YELLOW, "Presiona ENTER para volver al menu...");
                scanner.nextLine();
            }
        }
    }

    // ─── Demos ────────────────────────────────────────────────────────────────

    private void runDemo1() {
        printHeader("DEMO 1 — Workflow Simple (sin LLM)");
        System.out.print(YELLOW + "Ingresa un texto: " + RESET);
        String input = scanner.nextLine().trim();
        if (input.isBlank()) input = "Hola Mundo desde Shark Graph";

        var resultado = demoService.demoWorkflowSimple(input);
        print(GREEN, "Resultado: " + resultado.get("resultado"));
    }

    private void runDemo2() {
        printHeader("DEMO 2 — Conditional Edge (clasificador de sentimiento)");
        System.out.print(YELLOW + "Ingresa un mensaje: " + RESET);
        String input = scanner.nextLine().trim();
        if (input.isBlank()) input = "Todo esta genial hoy";

        var resultado = demoService.demoConditionalEdge(input);
        print(GREEN, "Sentimiento: " + resultado.get("sentimiento"));
        print(GREEN, "Respuesta:   " + resultado.get("resultado"));
    }

    private void runDemo3() {
        printHeader("DEMO 3 — Workflow Asincrono (CompletableFuture)");
        print(CYAN, "Ejecutando 3 nodos en cadena asincrona...");
        demoService.demoAsync();
        print(GREEN, "Demo asincrono finalizado. Revisa los logs de arriba.");
    }

    private void runDemo4() {
        printHeader("DEMO 4 — Workflows en Paralelo");
        print(CYAN, "Ejecutando 3 workflows al mismo tiempo...");
        demoService.demoAsyncParalelo();
        print(GREEN, "Demo paralelo finalizado. Revisa los logs de arriba.");
    }

    private void runDemo5() {
        printHeader("DEMO 5 — Weather (LLM + Nominatim + Open-Meteo)");
        System.out.print(YELLOW + "Ingresa tu consulta de clima: " + RESET);
        String input = scanner.nextLine().trim();
        if (input.isBlank()) input = "dame la temperatura de jujuy";

        print(CYAN, "Consultando...");
        String respuesta = weatherService.consultarTemperatura(input);
        print(GREEN, respuesta);
    }

    // ─── Chat con LLM y memoria ───────────────────────────────────────────────

    private void runChat() {
        printHeader("DEMO 6 — Chat con LLM y Memoria");

        String sessionId = "chat-" + UUID.randomUUID().toString().substring(0, 8);
        print(CYAN,   "Session ID: " + sessionId);
        print(YELLOW, "Escribe 'exit' para volver al menu.");
        print(YELLOW, "El agente recordara todo lo que le digas en esta sesion.");
        System.out.println();

        while (true) {
            System.out.print(BOLD + GREEN + "Vos: " + RESET);
            String input = scanner.nextLine().trim();

            if (input.isBlank()) continue;
            if ("exit".equalsIgnoreCase(input)) {
                print(CYAN, "Chat finalizado. Historial guardado con session: " + sessionId);
                break;
            }

            print(CYAN, "Pensando...");
            try {
                String respuesta = demoService.chat(sessionId, input);
                System.out.println(BOLD + YELLOW + "Agente: " + RESET + respuesta);
            } catch (Exception e) {
                print(RED, "Error: " + e.getMessage());
                print(RED, "Asegurate de que Ollama este corriendo.");
            }
            System.out.println();
        }
    }

    // ─── Chat de clima con memoria ────────────────────────────────────────────

    private void runWeatherChat() {
        printHeader("DEMO 7 — Chat de Clima");
        print(YELLOW, "Pregunta por el clima de cualquier ciudad.");
        print(YELLOW, "Escribe 'exit' para volver al menu.");
        System.out.println();

        while (true) {
            System.out.print(BOLD + GREEN + "Vos: " + RESET);
            String input = scanner.nextLine().trim();

            if (input.isBlank()) continue;
            if ("exit".equalsIgnoreCase(input)) {
                print(CYAN, "Chat de clima finalizado.");
                break;
            }

            print(CYAN, "Consultando temperatura...");
            try {
                String respuesta = weatherService.consultarTemperatura(input);
                System.out.println(BOLD + YELLOW + "Agente: " + RESET + respuesta);
            } catch (Exception e) {
                print(RED, "Error: " + e.getMessage());
            }
            System.out.println();
        }
    }

    // ─── Helpers de UI ────────────────────────────────────────────────────────

    private void printWelcome() {
        System.out.println();
        System.out.println(BOLD + CYAN + "  ╔══════════════════════════════════════════╗" + RESET);
        System.out.println(BOLD + CYAN + "  ║       SHARK GRAPH FRAMEWORK              ║" + RESET);
        System.out.println(BOLD + CYAN + "  ╚══════════════════════════════════════════╝" + RESET);
        System.out.println();
        System.out.println(GREEN + "  App lista! Si acabas de conectarte con:" + RESET);
        System.out.println(YELLOW + "  docker attach shark-graph-app" + RESET);
        System.out.println();
        System.out.println(GREEN + "  Presiona " + BOLD + "ENTER" + RESET + GREEN + " para ver el menu." + RESET);
        System.out.println();
    }

    private void printMenu() {
        System.out.println();
        System.out.println(BOLD + CYAN + "==========================================" + RESET);
        System.out.println(BOLD + CYAN + "        SHARK GRAPH FRAMEWORK             " + RESET);
        System.out.println(BOLD + CYAN + "==========================================" + RESET);
        System.out.println(YELLOW + "  1." + RESET + " Demo Workflow Simple (sin LLM)");
        System.out.println(YELLOW + "  2." + RESET + " Demo Conditional Edge");
        System.out.println(YELLOW + "  3." + RESET + " Demo Workflow Asincrono");
        System.out.println(YELLOW + "  4." + RESET + " Demo Workflows en Paralelo");
        System.out.println(YELLOW + "  5." + RESET + " Demo Weather (LLM + APIs)");
        System.out.println(YELLOW + "  6." + RESET + " Chat con LLM " + GREEN + "[con memoria]" + RESET);
        System.out.println(YELLOW + "  7." + RESET + " Chat de Clima");
        System.out.println(RED    + "  0." + RESET + " Salir");
        System.out.println(CYAN + "------------------------------------------" + RESET);
        System.out.print(BOLD + "Elige una opcion: " + RESET);
    }

    private void printHeader(String titulo) {
        System.out.println(BOLD + CYAN + "\n--- " + titulo + " ---" + RESET);
    }

    private void print(String color, String msg) {
        System.out.println(color + msg + RESET);
    }
}
