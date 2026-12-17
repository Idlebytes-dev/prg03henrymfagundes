package br.com.ifba.simulacao;

import br.com.ifba.simulacao.view.SimulationWorkerQueue;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import javax.swing.Timer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ArchitectureAndUiLifecycleTest {

    private static final List<String> FORBIDDEN_DOMAIN_IMPORTS = List.of(
            "import javax.swing.",
            "import java.awt.",
            "import org.springframework.",
            "import jakarta.persistence.",
            "import org.hibernate."
    );

    @Test
    void nucleoDeDominioESimulacaoDevePermanecer100PorCentoJavaPuro() throws Exception {
        Path root = Path.of("src/main/java/br/com/ifba");
        List<Path> pureDomainDirs = List.of(
                root.resolve("sessao/entity"),
                root.resolve("sessao/estado"),
                root.resolve("simulacao/circuito"),
                root.resolve("simulacao/pneu"),
                root.resolve("simulacao/fisica"),
                root.resolve("simulacao/modelo"),
                root.resolve("simulacao/estrategia"),
                root.resolve("simulacao/motor")
        );

        List<String> violations = new ArrayList<>();
        for (Path dir : pureDomainDirs) {
            try (Stream<Path> files = Files.walk(dir)) {
                for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                    String content = Files.readString(file);
                    for (String forbidden : FORBIDDEN_DOMAIN_IMPORTS) {
                        if (content.contains(forbidden)) {
                            violations.add(file + " -> " + forbidden);
                        }
                    }
                }
            }
        }
        assertTrue(violations.isEmpty(),
                "Dependências de UI/framework encontradas no núcleo de domínio puro: " + violations);
    }

    @Test
    void filaAssincronaDeveDescartarResultadosObsoletosEEncerrarLimpamente() throws Exception {
        var pool = Executors.newFixedThreadPool(2);
        var queue = new SimulationWorkerQueue(pool, Runnable::run);
        var delivered = new CopyOnWriteArrayList<String>();
        var task1Started = new CountDownLatch(1);
        var releaseTask1 = new CountDownLatch(1);
        var task2Done = new CountDownLatch(1);

        queue.submit(() -> {
            task1Started.countDown();
            try {
                releaseTask1.await(2, TimeUnit.SECONDS);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            return "OBSOLETO";
        }, delivered::add);

        assertTrue(task1Started.await(2, TimeUnit.SECONDS));

        queue.submit(() -> "ATUAL", val -> {
            delivered.add(val);
            task2Done.countDown();
        });

        assertTrue(task2Done.await(2, TimeUnit.SECONDS));
        releaseTask1.countDown();
        Thread.sleep(80);

        assertEquals(List.of("ATUAL"), delivered,
                "Apenas o resultado da versão mais recente deve ser entregue à UI");

        // Verificar desligamento limpo do worker e de um Timer Swing
        Timer timer = new Timer(200, e -> {});
        timer.start();
        assertTrue(timer.isRunning());
        timer.stop();
        queue.shutdown();

        assertFalse(timer.isRunning());
        assertTrue(queue.isShutdown());
        assertEquals(-1L, queue.submit(() -> "IGNORADO", delivered::add));
    }
}
