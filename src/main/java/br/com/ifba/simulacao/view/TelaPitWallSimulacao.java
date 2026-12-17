package br.com.ifba.simulacao.view;

import br.com.ifba.simulacao.modelo.RaceSnapshot;
import br.com.ifba.simulacao.motor.SimulationConfig;
import java.awt.Dimension;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.Objects;
import java.util.function.Consumer;
import javax.swing.JFrame;

/**
 * Janela Swing que hospeda o {@link PitWallPanel}, garantindo encerramento limpo
 * de timers e workers no fechamento.
 */
public final class TelaPitWallSimulacao extends JFrame {

    private final PitWallPanel pitWallPanel;

    public TelaPitWallSimulacao(SimulationConfig config, Runnable onOpenSetup, Runnable onOpenManagement) {
        this(config, onOpenSetup, onOpenManagement, null);
    }

    public TelaPitWallSimulacao(SimulationConfig config, Runnable onOpenSetup, Runnable onOpenManagement,
                                Consumer<RaceSnapshot> onSaveSnapshot) {
        super("ApexOptima — Pit-Wall de Estratégia F1 • " + Objects.requireNonNull(config).circuit().displayNameWithSeason());
        Runnable closeAndOpenSetup = onOpenSetup != null ? () -> {
            dispose();
            onOpenSetup.run();
        } : null;

        this.pitWallPanel = new PitWallPanel(config, closeAndOpenSetup, onOpenManagement, onSaveSnapshot);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setContentPane(pitWallPanel);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                shutdownResources();
            }

            @Override
            public void windowClosed(WindowEvent e) {
                shutdownResources();
            }
        });

        setPreferredSize(new Dimension(1366, 780));
        setMinimumSize(new Dimension(1200, 680));
        pack();
        pitWallPanel.adjustDividerForWidth(getWidth());
        setLocationRelativeTo(null);
    }

    public void shutdownResources() {
        pitWallPanel.shutdownResources();
    }

    public boolean isTimerRunning() {
        return pitWallPanel.isTimerRunning();
    }

    public boolean isWorkerPoolShutdown() {
        return pitWallPanel.isWorkerPoolShutdown();
    }

    public RaceSnapshot getCurrentSnapshot() {
        return pitWallPanel.getCurrentSnapshot();
    }
}
