package com.accenture.langgraph.memory;

import com.accenture.langgraph.core.SharkState;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Implementación en memoria del StateStore.
 * Usa un ConcurrentHashMap para ser thread-safe.
 * El estado se pierde al reiniciar la aplicación.
 */
@Component
public class InMemoryStateStore implements StateStore {

    private final Map<String, SharkState> store = new ConcurrentHashMap<>();

    @Override
    public void save(String sessionId, SharkState state) {
        store.put(sessionId, state.copy());
    }

    @Override
    public Optional<SharkState> load(String sessionId) {
        return Optional.ofNullable(store.get(sessionId)).map(SharkState::copy);
    }

    @Override
    public void delete(String sessionId) {
        store.remove(sessionId);
    }

    @Override
    public boolean exists(String sessionId) {
        return store.containsKey(sessionId);
    }

    public int size() {
        return store.size();
    }

    public void clear() {
        store.clear();
    }
}
