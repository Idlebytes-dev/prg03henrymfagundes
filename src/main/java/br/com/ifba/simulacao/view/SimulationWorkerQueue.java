package br.com.ifba.simulacao.view;

import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.SwingUtilities;

/**
 * Fila assíncrona com versionamento monotônico que executa cálculos fora da EDT
 * e descarta automaticamente resultados obsoletos quando uma nova ação ocorre.
 */
public final class SimulationWorkerQueue {

    private final ExecutorService executor;
    private final Executor uiDispatcher;
    private final AtomicLong latestVersion = new AtomicLong(0L);

    public SimulationWorkerQueue(String threadName) {
        this(Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, threadName);
            t.setDaemon(true);
            return t;
        }), SwingUtilities::invokeLater);
    }

    /** Construtor para injeção determinística em testes unitários. */
    public SimulationWorkerQueue(ExecutorService executor, Executor uiDispatcher) {
        this.executor = Objects.requireNonNull(executor, "executor é obrigatório");
        this.uiDispatcher = Objects.requireNonNull(uiDispatcher, "uiDispatcher é obrigatório");
    }

    public <T> long submit(Supplier<T> backgroundTask, Consumer<T> onLatestResult) {
        if (executor.isShutdown()) {
            return -1L;
        }
        long version = latestVersion.incrementAndGet();
        executor.execute(() -> {
            if (version != latestVersion.get()) {
                return;
            }
            T result = backgroundTask.get();
            if (version != latestVersion.get()) {
                return;
            }
            uiDispatcher.execute(() -> {
                if (!executor.isShutdown() && version == latestVersion.get()) {
                    onLatestResult.accept(result);
                }
            });
        });
        return version;
    }

    public void shutdown() {
        latestVersion.incrementAndGet();
        executor.shutdownNow();
    }

    public boolean isShutdown() {
        return executor.isShutdown();
    }
}
