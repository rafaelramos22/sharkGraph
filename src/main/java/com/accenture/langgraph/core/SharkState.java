package com.accenture.langgraph.core;

import org.springframework.ai.chat.messages.Message;

import java.util.*;

/**
 * Estado compartido que fluye a través de todos los nodos del grafo.
 * Contiene datos de negocio (key/value) y el historial de mensajes para la memoria del agente.
 */
public class SharkState {

    private final Map<String, Object> data = new HashMap<>();
    private final List<Message> messageHistory = new ArrayList<>();
    private boolean finished = false;

    // ─── Datos de negocio ────────────────────────────────────────────────────

    public SharkState put(String key, Object value) {
        data.put(key, value);
        return this;
    }

    public Object get(String key) {
        return data.get(key);
    }

    @SuppressWarnings("unchecked")
    public <T> T get(String key, Class<T> type) {
        return type.cast(data.get(key));
    }

    public Map<String, Object> getData() {
        return Collections.unmodifiableMap(data);
    }

    public boolean containsKey(String key) {
        return data.containsKey(key);
    }

    // ─── Historial de mensajes (memoria) ─────────────────────────────────────

    public SharkState addMessage(Message message) {
        messageHistory.add(message);
        return this;
    }

    public List<Message> getMessageHistory() {
        return Collections.unmodifiableList(messageHistory);
    }

    public void clearHistory() {
        messageHistory.clear();
    }

    // ─── Control del workflow ─────────────────────────────────────────────────

    public boolean isFinished() {
        return finished;
    }

    public SharkState setFinished(boolean finished) {
        this.finished = finished;
        return this;
    }

    // ─── Copia del estado (para stream) ──────────────────────────────────────

    public SharkState copy() {
        SharkState copy = new SharkState();
        copy.data.putAll(this.data);
        copy.messageHistory.addAll(this.messageHistory);
        copy.finished = this.finished;
        return copy;
    }

    @Override
    public String toString() {
        return "SharkState{data=" + data + ", messages=" + messageHistory.size() + ", finished=" + finished + "}";
    }
}
