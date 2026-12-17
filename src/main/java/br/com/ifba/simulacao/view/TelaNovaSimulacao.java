package br.com.ifba.simulacao.view;

import br.com.ifba.simulacao.circuito.CircuitCatalog;
import br.com.ifba.simulacao.motor.ScenarioPreset;
import br.com.ifba.simulacao.motor.SimulationConfig;
import br.com.ifba.usuario.view.TelaListagemUsuario;
import br.com.ifba.usuario.view.TelaPerfis;
import java.awt.Dimension;
import javax.swing.JFrame;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

/**
 * Janela Swing "Nova Simulação" acessível após login (Spring) ou no modo demonstração offline.
 */
@Component
@Scope("prototype")
public final class TelaNovaSimulacao extends JFrame {

    private final CircuitCatalog circuitCatalog;
    private final Runnable onOpenUsers;
    private final Runnable onOpenProfiles;
    private final boolean offlineMode;
    private final NovaSimulacaoPanel panel;

    @Autowired
    public TelaNovaSimulacao(
            ObjectProvider<TelaListagemUsuario> listagens,
            ObjectProvider<TelaPerfis> telasPerfis) {
        this(
                CircuitCatalog.loadDefault(),
                listagens != null ? () -> abrirJanela(listagens.getObject()) : null,
                telasPerfis != null ? () -> abrirJanela(telasPerfis.getObject()) : null,
                false
        );
    }

    public static TelaNovaSimulacao criarModoOffline() {
        return new TelaNovaSimulacao(CircuitCatalog.loadDefault(), null, null, true);
    }

    public TelaNovaSimulacao(
            CircuitCatalog circuitCatalog,
            Runnable onOpenUsers,
            Runnable onOpenProfiles,
            boolean offlineMode) {
        super("ApexOptima — Nova Simulação de Estratégia F1");
        this.circuitCatalog = circuitCatalog;
        this.onOpenUsers = onOpenUsers;
        this.onOpenProfiles = onOpenProfiles;
        this.offlineMode = offlineMode;

        setDefaultCloseOperation(offlineMode ? EXIT_ON_CLOSE : DISPOSE_ON_CLOSE);
        this.panel = new NovaSimulacaoPanel(
                circuitCatalog, onOpenUsers, onOpenProfiles, this::launchPitWall, offlineMode);
        setContentPane(panel);

        setPreferredSize(new Dimension(1280, 720));
        setMinimumSize(new Dimension(1140, 660));
        pack();
        setLocationRelativeTo(null);
    }

    private static void abrirJanela(JFrame frame) {
        frame.setVisible(true);
        frame.toFront();
    }

    public void applyPreset(ScenarioPreset preset) {
        panel.applyPreset(preset);
    }

    public SimulationConfig buildConfigFromInputs() {
        return panel.buildConfigFromInputs();
    }

    private void launchPitWall(SimulationConfig cfg) {
        Runnable reopenSetup = () -> {
            TelaNovaSimulacao nova = new TelaNovaSimulacao(circuitCatalog, onOpenUsers, onOpenProfiles, offlineMode);
            nova.setVisible(true);
        };
        TelaPitWallSimulacao pitWall = new TelaPitWallSimulacao(cfg, reopenSetup, onOpenUsers);
        pitWall.setVisible(true);
        dispose();
    }
}
