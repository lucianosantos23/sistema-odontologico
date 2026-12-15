package com.sistema.odontologico.config;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Contador por chave em janela fixa, em memória. Adequado a uma única instância da API;
 * com várias instâncias, troque por um armazenamento compartilhado (ex.: Redis).
 */
public class AttemptCounter {

    private static final int PURGE_THRESHOLD = 10_000;

    private record Window(long startMillis, int count) {
    }

    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
    private final long windowMillis;

    public AttemptCounter(Duration window) {
        this.windowMillis = window.toMillis();
    }

    /** Registra uma ocorrência e devolve o total na janela atual. */
    public int increment(String key) {
        long now = System.currentTimeMillis();
        purgeIfLarge(now);
        return windows.merge(key, new Window(now, 1),
                (atual, novo) -> expirou(atual, now) ? novo : new Window(atual.startMillis, atual.count + 1)).count;
    }

    public int count(String key) {
        Window window = windows.get(key);
        return window == null || expirou(window, System.currentTimeMillis()) ? 0 : window.count;
    }

    /** Segundos até a janela da chave terminar (mínimo 1). */
    public long secondsUntilReset(String key) {
        Window window = windows.get(key);
        if (window == null) {
            return 1;
        }
        long restante = window.startMillis + windowMillis - System.currentTimeMillis();
        return Math.max(1, (restante + 999) / 1000);
    }

    public void reset(String key) {
        windows.remove(key);
    }

    private boolean expirou(Window window, long now) {
        return now - window.startMillis >= windowMillis;
    }

    private void purgeIfLarge(long now) {
        if (windows.size() > PURGE_THRESHOLD) {
            windows.values().removeIf(window -> expirou(window, now));
        }
    }
}
