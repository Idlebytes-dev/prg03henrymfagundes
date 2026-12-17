package br.com.ifba.simulacao;

import br.com.ifba.simulacao.circuito.CircuitCatalog;
import br.com.ifba.simulacao.motor.ScenarioCatalog;
import br.com.ifba.simulacao.motor.ScenarioPreset;
import br.com.ifba.simulacao.view.TelaNovaSimulacao;
import br.com.ifba.simulacao.view.TelaPitWallSimulacao;
import java.awt.EventQueue;
import javax.swing.UIManager;

/**
 * Inicializador autônomo do modo demonstração offline do ApexOptima.
 *
 * <p>Abre a mesma interface Swing e o mesmo motor de estratégia em Java puro
 * sem exigir login, Spring Boot, banco de dados PostgreSQL ou acesso à internet.</p>
 *
 * <p>Argumentos opcionais:
 * <ul>
 *   <li>{@code --cenario=<id>} seleciona um cenário específico (ex.: {@code interlagos-sc-referencia})</li>
 *   <li>{@code --pitwall} abre diretamente no cockpit pit-wall do cenário escolhido</li>
 * </ul>
 * </p>
 */
public final class ApexOptimaDemoLauncher {

    private ApexOptimaDemoLauncher() {
    }

    public static void main(String[] args) {
        String requestedScenario = null;
        boolean directPitWall = false;
        if (args != null) {
            for (String arg : args) {
                if ("--pitwall".equalsIgnoreCase(arg)) {
                    directPitWall = true;
                } else if (arg != null && arg.startsWith("--cenario=")) {
                    requestedScenario = arg.substring("--cenario=".length()).trim();
                }
            }
        }

        final String scenarioId = requestedScenario;
        final boolean openPitWall = directPitWall;

        EventQueue.invokeLater(() -> {
            applyLookAndFeel();
            CircuitCatalog circuits = CircuitCatalog.loadDefault();
            ScenarioCatalog scenarios = new ScenarioCatalog(circuits);
            ScenarioPreset preset = (scenarioId != null && !scenarioId.isBlank())
                    ? scenarios.requireById(scenarioId)
                    : scenarios.defaultPreset();

            if (openPitWall) {
                Runnable reopenSetup = () -> {
                    TelaNovaSimulacao setup = TelaNovaSimulacao.criarModoOffline();
                    setup.applyPreset(preset);
                    setup.setVisible(true);
                };
                TelaPitWallSimulacao pitWall = new TelaPitWallSimulacao(
                        preset.defaultConfig(), reopenSetup, null);
                pitWall.setDefaultCloseOperation(javax.swing.JFrame.EXIT_ON_CLOSE);
                pitWall.setVisible(true);
            } else {
                TelaNovaSimulacao setup = TelaNovaSimulacao.criarModoOffline();
                setup.applyPreset(preset);
                setup.setVisible(true);
            }
        });
    }

    private static void applyLookAndFeel() {
        try {
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception ignored) {
            // Mantém Look & Feel padrão da JVM
        }
    }
}
