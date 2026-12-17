package br.com.ifba.simulacao.view;

import br.com.ifba.simulacao.circuito.CircuitCatalog;
import br.com.ifba.simulacao.modelo.RaceSnapshot;
import br.com.ifba.simulacao.motor.ScenarioPreset;
import br.com.ifba.simulacao.motor.SimulationConfig;
import br.com.ifba.simulacao.persistence.controller.SimulacaoPersistenciaIController;
import br.com.ifba.simulacao.persistence.dto.ResumoCorridaSalva;
import br.com.ifba.usuario.view.TelaListagemUsuario;
import br.com.ifba.usuario.view.TelaPerfis;
import java.awt.Dimension;
import java.util.function.Consumer;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingWorker;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

/**
 * Janela Swing "Nova Simulação" acessível após login (Spring) ou no modo demonstração offline.
 */
@Component
@Scope("prototype")
@Slf4j
public final class TelaNovaSimulacao extends JFrame {

    private final CircuitCatalog circuitCatalog;
    private final Runnable onOpenUsers;
    private final Runnable onOpenProfiles;
    private final SimulacaoPersistenciaIController persistenciaController;
    private final boolean offlineMode;
    private final NovaSimulacaoPanel panel;
    private String usuarioAutenticadoLogin;

    @Autowired
    public TelaNovaSimulacao(
            ObjectProvider<TelaListagemUsuario> listagens,
            ObjectProvider<TelaPerfis> telasPerfis,
            ObjectProvider<SimulacaoPersistenciaIController> persistenciaProvider) {
        this(
                CircuitCatalog.loadDefault(),
                listagens != null ? () -> abrirJanela(listagens.getObject()) : null,
                telasPerfis != null ? () -> abrirJanela(telasPerfis.getObject()) : null,
                persistenciaProvider != null ? persistenciaProvider.getIfAvailable() : null,
                false
        );
    }

    public static TelaNovaSimulacao criarModoOffline() {
        return new TelaNovaSimulacao(CircuitCatalog.loadDefault(), null, null, null, true);
    }

    public TelaNovaSimulacao(
            CircuitCatalog circuitCatalog,
            Runnable onOpenUsers,
            Runnable onOpenProfiles,
            SimulacaoPersistenciaIController persistenciaController,
            boolean offlineMode) {
        super("ApexOptima — Nova Simulação de Estratégia F1");
        this.circuitCatalog = circuitCatalog;
        this.onOpenUsers = onOpenUsers;
        this.onOpenProfiles = onOpenProfiles;
        this.persistenciaController = persistenciaController;
        this.offlineMode = offlineMode;

        setDefaultCloseOperation(offlineMode ? EXIT_ON_CLOSE : DISPOSE_ON_CLOSE);
        Runnable openHistory = persistenciaController != null
                ? () -> new TelaHistoricoSimulacoes(this, persistenciaController).setVisible(true)
                : null;
        this.panel = new NovaSimulacaoPanel(
                circuitCatalog, onOpenUsers, onOpenProfiles, openHistory, this::launchPitWall, offlineMode);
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

    public void definirUsuarioAutenticado(String login) {
        this.usuarioAutenticadoLogin = login;
    }

    public void applyPreset(ScenarioPreset preset) {
        panel.applyPreset(preset);
    }

    public SimulationConfig buildConfigFromInputs() {
        return panel.buildConfigFromInputs();
    }

    private void launchPitWall(SimulationConfig cfg) {
        Runnable reopenSetup = () -> {
            TelaNovaSimulacao nova = new TelaNovaSimulacao(
                    circuitCatalog, onOpenUsers, onOpenProfiles, persistenciaController, offlineMode);
            nova.definirUsuarioAutenticado(usuarioAutenticadoLogin);
            nova.setVisible(true);
        };
        TelaPitWallSimulacao[] frameHolder = new TelaPitWallSimulacao[1];
        Consumer<RaceSnapshot> onSave = persistenciaController != null ? snapshot -> {
            String login = usuarioAutenticadoLogin;
            new SwingWorker<ResumoCorridaSalva, Void>() {
                @Override
                protected ResumoCorridaSalva doInBackground() {
                    return persistenciaController.salvar(snapshot, login);
                }

                @Override
                protected void done() {
                    try {
                        ResumoCorridaSalva salvo = get();
                        JOptionPane.showMessageDialog(frameHolder[0],
                                "Simulação #" + salvo.id() + " salva no PostgreSQL com sucesso!\n"
                                        + "Circuito: " + salvo.circuitoNome() + " • Paradas registradas: "
                                        + salvo.totalParadas(),
                                "Simulação Salva", JOptionPane.INFORMATION_MESSAGE);
                    } catch (Exception ex) {
                        log.error("Falha ao persistir simulação", ex);
                        JOptionPane.showMessageDialog(frameHolder[0],
                                "Não foi possível salvar a simulação no banco de dados.",
                                "Erro de Persistência", JOptionPane.ERROR_MESSAGE);
                    }
                }
            }.execute();
        } : null;

        TelaPitWallSimulacao pitWall = new TelaPitWallSimulacao(cfg, reopenSetup, onOpenUsers, onSave);
        frameHolder[0] = pitWall;
        pitWall.setVisible(true);
        dispose();
    }
}
