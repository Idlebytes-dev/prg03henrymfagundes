package br.com.ifba.simulacao.view;

import br.com.ifba.sessao.estado.FlagStatus;
import br.com.ifba.simulacao.fisica.PrecisionMillis;
import br.com.ifba.simulacao.modelo.CarStateSnapshot;
import br.com.ifba.simulacao.modelo.RaceEvent;
import br.com.ifba.simulacao.modelo.RaceSnapshot;
import br.com.ifba.simulacao.modelo.StrategyOption;
import br.com.ifba.simulacao.modelo.StrategyRecommendation;
import br.com.ifba.simulacao.modelo.StrategyRecommendation.CallType;
import br.com.ifba.simulacao.modelo.StrategyRecommendation.RiskLevel;
import br.com.ifba.simulacao.modelo.UndercutOvercutAnalysis;
import br.com.ifba.simulacao.motor.RaceSimulationEngine;
import br.com.ifba.simulacao.motor.SimulationConfig;
import br.com.ifba.simulacao.pneu.TireCompound;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.Graphics;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.plaf.basic.BasicTabbedPaneUI;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

/**
 * Painel completo do cockpit pit-wall de Fórmula 1 (desacoplado de JFrame para
 * permitir reuso, testes automatizados e renderização offscreen).
 */
public final class PitWallPanel extends JPanel {

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");

    private final RaceSimulationEngine engine;
    private final Runnable onRequestSetup;
    private final Runnable onOpenManagement;
    private final Consumer<RaceSnapshot> onSaveSnapshot;

    private final SimulationWorkerQueue workerQueue = new SimulationWorkerQueue("apexoptima-pitwall-worker");
    private final List<RecordedAction> recordedActions = new ArrayList<>();
    private List<RecordedAction> activeReplayQueue = List.of();
    private int replayCursor = 0;
    private boolean replaying = false;
    private boolean finishDialogShown = false;

    private Timer playbackTimer;
    private boolean playing = false;
    private double speedMultiplier = 1.0;
    private RaceSnapshot latestRenderedSnapshot;

    // Cabeçalho
    private final JLabel lblCircuit = PitWallTheme.createLabel("", PitWallTheme.FONT_TITLE, PitWallTheme.TEXT_PRIMARY);
    private final JLabel lblLapCounter = PitWallTheme.createLabel("", PitWallTheme.FONT_MONO_LG, PitWallTheme.ACCENT_CYAN);
    private final JLabel lblFlagBanner = PitWallTheme.createLabel("", PitWallTheme.FONT_BODY_BOLD, Color.WHITE);
    private final JLabel lblPitCostHeader = PitWallTheme.createLabel("", PitWallTheme.FONT_MONO_MD, PitWallTheme.TEXT_SECONDARY);
    private final JButton btnPlayPause = PitWallTheme.createSuccessButton("▶ Iniciar");
    private final JButton btnStep = PitWallTheme.createSecondaryButton("⏭ +1 Volta");
    private final JComboBox<String> cmbSpeed = new JComboBox<>(new String[]{"0,5x", "1x", "2x", "4x"});
    private final JButton btnReset = PitWallTheme.createSecondaryButton("↺ Reiniciar");
    private final JButton btnReplay = PitWallTheme.createSecondaryButton("⟳ Replay");

    // Torre de tempos
    private final TimingTowerPanel timingTower;

    // Cartão principal de estratégia
    private final JPanel strategyHeroCard = PitWallTheme.createPanel(PitWallTheme.BG_CARD);
    private final JLabel lblStrategyHeadline = PitWallTheme.createLabel("", PitWallTheme.FONT_HERO, PitWallTheme.TEXT_PRIMARY);
    private final JLabel lblStrategyDelta = PitWallTheme.createLabel("", PitWallTheme.FONT_MONO_HERO, PitWallTheme.ACCENT_EMERALD);
    private final JLabel lblStrategyChips = PitWallTheme.createLabel("", PitWallTheme.FONT_CAPTION, PitWallTheme.TEXT_SECONDARY);
    private final JTextArea txtStrategyExplanation = new JTextArea(2, 40);
    private final JTextArea txtMathBreakdown = new JTextArea(1, 40);
    private final JTextArea txtAlertsStrip = new JTextArea(2, 40);

    // Controles de bandeira e pit
    private final Map<FlagStatus, JButton> flagButtons = new EnumMap<>(FlagStatus.class);
    private final JComboBox<TireCompound> cmbPitCompound = new JComboBox<>(TireCompound.values());
    private final JButton btnPitAction = PitWallTheme.createPrimaryButton("Confirmar Box");
    private final JLabel lblTargetTelemetry = PitWallTheme.createLabel("", PitWallTheme.FONT_CAPTION, PitWallTheme.TEXT_SECONDARY);

    // Undercut vs Overcut
    private final JLabel lblRivalHeader = PitWallTheme.createLabel("", PitWallTheme.FONT_SECTION, PitWallTheme.TEXT_PRIMARY);
    private final JLabel lblTacticBadge = PitWallTheme.createLabel("", PitWallTheme.FONT_BADGE, PitWallTheme.ACCENT_CYAN);
    private final JLabel lblUndercutValue = PitWallTheme.createLabel("", PitWallTheme.FONT_MONO_MD, PitWallTheme.TEXT_PRIMARY);
    private final JLabel lblOvercutValue = PitWallTheme.createLabel("", PitWallTheme.FONT_MONO_MD, PitWallTheme.TEXT_PRIMARY);
    private final JTextArea txtRivalExplanation = new JTextArea(2, 26);

    // Gráficos, tabela de opções e feed
    private final CumulativeGainChartPanel gainChart = new CumulativeGainChartPanel();
    private final TireDegradationChartPanel wearChart = new TireDegradationChartPanel();
    private final OptionsTableModel optionsTableModel = new OptionsTableModel();
    private final JTable optionsTable = new JTable(optionsTableModel);
    private final EventFeedTableModel eventFeedModel = new EventFeedTableModel();
    private final JTable eventFeedTable = new JTable(eventFeedModel);
    private final JLabel lblLatestEventTicker = PitWallTheme.createLabel("", PitWallTheme.FONT_CAPTION, PitWallTheme.TEXT_SECONDARY);
    private final JSplitPane mainSplit;

    public PitWallPanel(SimulationConfig config, Runnable onRequestSetup, Runnable onOpenManagement) {
        this(config, onRequestSetup, onOpenManagement, null);
    }

    public PitWallPanel(SimulationConfig config, Runnable onRequestSetup, Runnable onOpenManagement,
                        Consumer<RaceSnapshot> onSaveSnapshot) {
        this.engine = new RaceSimulationEngine(Objects.requireNonNull(config));
        this.onRequestSetup = onRequestSetup;
        this.onOpenManagement = onOpenManagement;
        this.onSaveSnapshot = onSaveSnapshot;
        this.speedMultiplier = config.playbackSpeedMultiplier();
        this.timingTower = new TimingTowerPanel(this::handleSelectTarget, this::handleSelectRival);

        setBackground(PitWallTheme.BG_CANVAS);
        setOpaque(true);
        setLayout(new BorderLayout(0, 6));

        add(buildHeaderBar(), BorderLayout.NORTH);
        this.mainSplit = buildMainWorkspace();
        add(mainSplit, BorderLayout.CENTER);
        add(buildFooterTicker(), BorderLayout.SOUTH);

        configurePlaybackTimer();
        selectSpeedInCombo(this.speedMultiplier);

        renderSnapshot(engine.getSnapshot());
    }

    public void adjustDividerForWidth(int width) {
        int divider = Math.max(460, Math.min(600, (int) Math.round(width * 0.40)));
        mainSplit.setDividerLocation(divider);
    }

    private JPanel buildHeaderBar() {
        JPanel bar = new JPanel(new BorderLayout(10, 0));
        bar.setBackground(PitWallTheme.BG_HEADER);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, PitWallTheme.BORDER_SUBTLE),
                BorderFactory.createEmptyBorder(7, 12, 7, 12)));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        left.setOpaque(false);
        left.add(lblCircuit);
        left.add(lblLapCounter);

        JPanel center = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 0));
        center.setOpaque(false);
        lblFlagBanner.setOpaque(true);
        lblFlagBanner.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
        center.add(lblFlagBanner);
        center.add(lblPitCostHeader);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        right.setOpaque(false);
        PitWallTheme.styleInput(cmbSpeed);
        cmbSpeed.setPreferredSize(new Dimension(56, 26));
        cmbSpeed.addActionListener(e -> applySpeedFromCombo());

        Insets compact = new Insets(4, 8, 4, 8);
        btnPlayPause.setMargin(compact);
        btnStep.setMargin(compact);
        btnReset.setMargin(compact);
        btnReplay.setMargin(compact);
        btnStep.setText("⏭ +1V");

        btnPlayPause.addActionListener(e -> togglePlayPause());
        btnStep.addActionListener(e -> executeSingleStep());
        btnReset.addActionListener(e -> handleReset(false));
        btnReplay.addActionListener(e -> handleReplay());

        right.add(btnPlayPause);
        right.add(btnStep);
        right.add(cmbSpeed);
        right.add(btnReset);
        right.add(btnReplay);

        if (onSaveSnapshot != null) {
            JButton btnSave = PitWallTheme.createPrimaryButton("Salvar DB");
            btnSave.setMargin(compact);
            btnSave.addActionListener(e -> {
                if (latestRenderedSnapshot != null) {
                    onSaveSnapshot.accept(latestRenderedSnapshot);
                }
            });
            right.add(btnSave);
        }
        if (onRequestSetup != null) {
            JButton btnSetup = PitWallTheme.createSecondaryButton("Setup");
            btnSetup.setMargin(compact);
            btnSetup.addActionListener(e -> {
                shutdownResources();
                onRequestSetup.run();
            });
            right.add(btnSetup);
        }
        if (onOpenManagement != null) {
            JButton btnMgmt = PitWallTheme.createSecondaryButton("Gestão");
            btnMgmt.setMargin(compact);
            btnMgmt.addActionListener(e -> onOpenManagement.run());
            right.add(btnMgmt);
        }

        bar.add(left, BorderLayout.WEST);
        bar.add(center, BorderLayout.CENTER);
        bar.add(right, BorderLayout.EAST);
        return bar;
    }

    private JSplitPane buildMainWorkspace() {
        JPanel rightCol = new JPanel(new BorderLayout(0, 8));
        rightCol.setBackground(PitWallTheme.BG_CANVAS);
        rightCol.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 10));

        JPanel topStack = new JPanel();
        topStack.setLayout(new BoxLayout(topStack, BoxLayout.Y_AXIS));
        topStack.setOpaque(false);

        topStack.add(buildStrategyHeroCard());
        topStack.add(Box.createVerticalStrut(8));
        topStack.add(buildTacticalControlsRow());
        rightCol.add(topStack, BorderLayout.NORTH);
        rightCol.add(buildAnalyticsTabs(), BorderLayout.CENTER);

        JPanel leftCol = new JPanel(new BorderLayout());
        leftCol.setBackground(PitWallTheme.BG_CANVAS);
        leftCol.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 4));
        leftCol.add(timingTower, BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftCol, rightCol);
        split.setBackground(PitWallTheme.BG_CANVAS);
        split.setBorder(null);
        split.setDividerSize(6);
        split.setResizeWeight(0.40);
        split.setDividerLocation(515);
        return split;
    }

    private JPanel buildStrategyHeroCard() {
        strategyHeroCard.setLayout(new BorderLayout(10, 5));
        strategyHeroCard.setBorder(PitWallTheme.accentCardBorder(PitWallTheme.ACCENT_CYAN));

        JPanel topRow = new JPanel(new BorderLayout(10, 0));
        topRow.setOpaque(false);

        JPanel titleCol = new JPanel(new BorderLayout(0, 2));
        titleCol.setOpaque(false);
        titleCol.add(PitWallTheme.createLabel("RECOMENDAÇÃO ESTRATÉGICA EM TEMPO REAL",
                PitWallTheme.FONT_BADGE, PitWallTheme.TEXT_MUTED), BorderLayout.NORTH);
        titleCol.add(lblStrategyHeadline, BorderLayout.CENTER);
        titleCol.add(lblStrategyChips, BorderLayout.SOUTH);

        JPanel deltaBox = new JPanel(new BorderLayout(0, 2));
        deltaBox.setOpaque(false);
        JLabel lblDeltaCaption = PitWallTheme.createLabel("SALDO ESPERADO",
                PitWallTheme.FONT_BADGE, PitWallTheme.TEXT_MUTED);
        lblDeltaCaption.setHorizontalAlignment(SwingConstants.RIGHT);
        lblStrategyDelta.setHorizontalAlignment(SwingConstants.RIGHT);
        deltaBox.add(lblDeltaCaption, BorderLayout.NORTH);
        deltaBox.add(lblStrategyDelta, BorderLayout.CENTER);

        topRow.add(titleCol, BorderLayout.CENTER);
        topRow.add(deltaBox, BorderLayout.EAST);

        txtStrategyExplanation.setEditable(false);
        txtStrategyExplanation.setLineWrap(true);
        txtStrategyExplanation.setWrapStyleWord(true);
        txtStrategyExplanation.setOpaque(false);
        txtStrategyExplanation.setFont(PitWallTheme.FONT_BODY);
        txtStrategyExplanation.setForeground(PitWallTheme.TEXT_PRIMARY);
        txtStrategyExplanation.setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0));

        JPanel bottomStack = new JPanel();
        bottomStack.setLayout(new BoxLayout(bottomStack, BoxLayout.Y_AXIS));
        bottomStack.setOpaque(false);
        configureWrappedArea(txtMathBreakdown, PitWallTheme.FONT_MONO_SM, PitWallTheme.ACCENT_CYAN);
        configureWrappedArea(txtAlertsStrip, PitWallTheme.FONT_BADGE, PitWallTheme.ACCENT_AMBER);
        bottomStack.add(txtMathBreakdown);
        bottomStack.add(Box.createVerticalStrut(3));
        bottomStack.add(txtAlertsStrip);

        strategyHeroCard.add(topRow, BorderLayout.NORTH);
        strategyHeroCard.add(txtStrategyExplanation, BorderLayout.CENTER);
        strategyHeroCard.add(bottomStack, BorderLayout.SOUTH);
        return strategyHeroCard;
    }

    private JPanel buildTacticalControlsRow() {
        JPanel row = new JPanel(new GridLayout(1, 2, 8, 0));
        row.setOpaque(false);

        JPanel ctrlCard = PitWallTheme.createPanel(PitWallTheme.BG_PANEL);
        ctrlCard.setLayout(new BorderLayout(0, 6));
        ctrlCard.setBorder(PitWallTheme.cardBorder());
        ctrlCard.add(PitWallTheme.createLabel("CONTROLE DE BANDEIRA E PARADA NOS BOXES",
                PitWallTheme.FONT_BADGE, PitWallTheme.TEXT_SECONDARY), BorderLayout.NORTH);

        JPanel flagRow = new JPanel(new GridLayout(1, 4, 4, 0));
        flagRow.setOpaque(false);
        for (FlagStatus flag : FlagStatus.values()) {
            JButton btn = PitWallTheme.createButton(
                    flag.getSiglaPtBr(),
                    PitWallTheme.BG_CARD_ELEVATED,
                    PitWallTheme.TEXT_PRIMARY,
                    PitWallTheme.flagAccentColor(flag));
            btn.setFont(PitWallTheme.FONT_BADGE);
            btn.setMargin(new Insets(5, 3, 5, 3));
            btn.setToolTipText("Alterar imediatamente para " + flag.getNomePtBr());
            btn.addActionListener(e -> handleFlagChange(flag));
            flagButtons.put(flag, btn);
            flagRow.add(btn);
        }

        JPanel pitRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        pitRow.setOpaque(false);
        pitRow.add(PitWallTheme.createLabel("Composto:", PitWallTheme.FONT_CAPTION, PitWallTheme.TEXT_SECONDARY));
        PitWallTheme.styleInput(cmbPitCompound);
        cmbPitCompound.setRenderer(new CompoundComboRenderer());
        cmbPitCompound.setPreferredSize(new Dimension(108, 28));
        btnPitAction.addActionListener(e -> handlePitAction());
        pitRow.add(cmbPitCompound);
        pitRow.add(btnPitAction);

        JPanel centerCtrl = new JPanel();
        centerCtrl.setLayout(new BoxLayout(centerCtrl, BoxLayout.Y_AXIS));
        centerCtrl.setOpaque(false);
        centerCtrl.add(flagRow);
        centerCtrl.add(Box.createVerticalStrut(6));
        centerCtrl.add(pitRow);

        ctrlCard.add(centerCtrl, BorderLayout.CENTER);
        ctrlCard.add(lblTargetTelemetry, BorderLayout.SOUTH);

        JPanel rivalCard = PitWallTheme.createPanel(PitWallTheme.BG_PANEL);
        rivalCard.setLayout(new BorderLayout(0, 5));
        rivalCard.setBorder(PitWallTheme.cardBorder());

        JPanel rivalHeaderRow = new JPanel(new BorderLayout(6, 0));
        rivalHeaderRow.setOpaque(false);
        rivalHeaderRow.add(lblRivalHeader, BorderLayout.WEST);
        rivalHeaderRow.add(lblTacticBadge, BorderLayout.EAST);

        JPanel metricsRow = new JPanel(new GridLayout(1, 2, 8, 0));
        metricsRow.setOpaque(false);
        metricsRow.add(lblUndercutValue);
        metricsRow.add(lblOvercutValue);

        txtRivalExplanation.setEditable(false);
        txtRivalExplanation.setLineWrap(true);
        txtRivalExplanation.setWrapStyleWord(true);
        txtRivalExplanation.setOpaque(false);
        txtRivalExplanation.setFont(PitWallTheme.FONT_CAPTION);
        txtRivalExplanation.setForeground(PitWallTheme.TEXT_SECONDARY);

        rivalCard.add(rivalHeaderRow, BorderLayout.NORTH);
        rivalCard.add(metricsRow, BorderLayout.CENTER);
        rivalCard.add(txtRivalExplanation, BorderLayout.SOUTH);

        row.add(ctrlCard);
        row.add(rivalCard);
        return row;
    }

    private JTabbedPane buildAnalyticsTabs() {
        JTabbedPane tabs = new JTabbedPane();
        tabs.setBackground(PitWallTheme.BG_PANEL);
        tabs.setForeground(PitWallTheme.TEXT_PRIMARY);
        tabs.setFont(PitWallTheme.FONT_BODY_BOLD);
        tabs.setUI(new DarkPitWallTabbedPaneUI());

        JPanel chartsSplit = new JPanel(new GridLayout(1, 2, 8, 0));
        chartsSplit.setBackground(PitWallTheme.BG_CANVAS);
        chartsSplit.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0));

        JPanel gainCard = PitWallTheme.createPanel(PitWallTheme.BG_PANEL);
        gainCard.setLayout(new BorderLayout());
        gainCard.setBorder(BorderFactory.createLineBorder(PitWallTheme.BORDER_SUBTLE, 1));
        gainCard.add(gainChart, BorderLayout.CENTER);

        JPanel wearCard = PitWallTheme.createPanel(PitWallTheme.BG_PANEL);
        wearCard.setLayout(new BorderLayout());
        wearCard.setBorder(BorderFactory.createLineBorder(PitWallTheme.BORDER_SUBTLE, 1));
        wearCard.add(wearChart, BorderLayout.CENTER);

        chartsSplit.add(gainCard);
        chartsSplit.add(wearCard);
        tabs.addTab("Gráficos (Ganho + Desgaste)", chartsSplit);

        styleAnalyticsTable(optionsTable);
        optionsTable.getColumnModel().getColumn(0).setPreferredWidth(155);
        optionsTable.getColumnModel().getColumn(1).setPreferredWidth(64);
        optionsTable.getColumnModel().getColumn(2).setPreferredWidth(82);
        optionsTable.getColumnModel().getColumn(3).setPreferredWidth(76);
        optionsTable.getColumnModel().getColumn(4).setPreferredWidth(72);
        optionsTable.getColumnModel().getColumn(5).setPreferredWidth(86);
        optionsTable.getColumnModel().getColumn(6).setPreferredWidth(82);
        JScrollPane optScroll = new JScrollPane(optionsTable);
        PitWallTheme.styleScrollPane(optScroll);
        tabs.addTab("Matriz de Estratégias", optScroll);

        styleAnalyticsTable(eventFeedTable);
        eventFeedTable.getColumnModel().getColumn(0).setMaxWidth(52);
        eventFeedTable.getColumnModel().getColumn(1).setMaxWidth(96);
        eventFeedTable.getColumnModel().getColumn(2).setPreferredWidth(190);
        eventFeedTable.getColumnModel().getColumn(3).setPreferredWidth(320);
        JScrollPane feedScroll = new JScrollPane(eventFeedTable);
        PitWallTheme.styleScrollPane(feedScroll);
        tabs.addTab("Feed de Eventos da Corrida", feedScroll);

        return tabs;
    }

    private void styleAnalyticsTable(JTable tbl) {
        tbl.setBackground(PitWallTheme.BG_ROW_EVEN);
        tbl.setForeground(PitWallTheme.TEXT_PRIMARY);
        tbl.setRowHeight(24);
        tbl.setGridColor(new Color(0x1E, 0x29, 0x3B));
        tbl.setShowVerticalLines(false);
        tbl.setFillsViewportHeight(true);
        tbl.getTableHeader().setBackground(PitWallTheme.BG_HEADER);
        tbl.getTableHeader().setForeground(PitWallTheme.TEXT_SECONDARY);
        tbl.getTableHeader().setFont(PitWallTheme.FONT_BADGE);
        tbl.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(
                    JTable t, Object val, boolean sel, boolean focus, int row, int col) {
                super.getTableCellRendererComponent(t, val, sel, focus, row, col);
                setBackground(sel ? new Color(0x22, 0x3B, 0x5A)
                        : (row % 2 == 0 ? PitWallTheme.BG_ROW_EVEN : PitWallTheme.BG_ROW_ODD));
                setForeground(PitWallTheme.TEXT_PRIMARY);
                setFont(col >= 2 && t == optionsTable ? PitWallTheme.FONT_MONO_SM : PitWallTheme.FONT_BODY);
                setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 6));
                if (t == optionsTable && col == 5 && val != null) {
                    String s = val.toString();
                    if (s.startsWith("+")) {
                        setForeground(PitWallTheme.ACCENT_EMERALD);
                    } else if (s.startsWith("-")) {
                        setForeground(PitWallTheme.ACCENT_RED);
                    }
                } else if (t == optionsTable && col == 1 && "ILEGAL".equals(val)) {
                    setForeground(PitWallTheme.ACCENT_RED);
                }
                return this;
            }
        });
    }

    private JPanel buildFooterTicker() {
        JPanel footer = new JPanel(new BorderLayout(10, 0));
        footer.setBackground(PitWallTheme.BG_HEADER);
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, PitWallTheme.BORDER_SUBTLE),
                BorderFactory.createEmptyBorder(5, 14, 5, 14)));
        footer.add(PitWallTheme.createLabel("FEED AO VIVO:", PitWallTheme.FONT_BADGE, PitWallTheme.ACCENT_CYAN),
                BorderLayout.WEST);
        footer.add(lblLatestEventTicker, BorderLayout.CENTER);
        return footer;
    }

    private void configurePlaybackTimer() {
        playbackTimer = new Timer(computeDelayMillis(speedMultiplier), e -> executeSingleStep());
        playbackTimer.setRepeats(true);
    }

    private int computeDelayMillis(double speed) {
        return Math.max(150, (int) Math.round(1200.0 / speed));
    }

    private void selectSpeedInCombo(double speed) {
        if (speed <= 0.6) {
            cmbSpeed.setSelectedIndex(0);
        } else if (speed <= 1.2) {
            cmbSpeed.setSelectedIndex(1);
        } else if (speed <= 2.5) {
            cmbSpeed.setSelectedIndex(2);
        } else {
            cmbSpeed.setSelectedIndex(3);
        }
    }

    private void applySpeedFromCombo() {
        int idx = cmbSpeed.getSelectedIndex();
        speedMultiplier = switch (idx) {
            case 0 -> 0.5;
            case 2 -> 2.0;
            case 3 -> 4.0;
            default -> 1.0;
        };
        if (playbackTimer != null) {
            playbackTimer.setDelay(computeDelayMillis(speedMultiplier));
        }
    }

    private void togglePlayPause() {
        if (latestRenderedSnapshot != null && latestRenderedSnapshot.finished()) {
            return;
        }
        if (playing) {
            pausePlayback();
        } else {
            startPlayback();
        }
    }

    private void startPlayback() {
        if (latestRenderedSnapshot != null && latestRenderedSnapshot.flagStatus() == FlagStatus.RED) {
            return;
        }
        playing = true;
        btnPlayPause.setText("⏸ Pausar");
        playbackTimer.setDelay(computeDelayMillis(speedMultiplier));
        playbackTimer.start();
    }

    private void pausePlayback() {
        playing = false;
        btnPlayPause.setText("▶ Iniciar");
        if (playbackTimer != null) {
            playbackTimer.stop();
        }
    }

    private void executeSingleStep() {
        runAsyncEngineAction(() -> {
            if (replaying) {
                applyReplayActionsForCurrentLap();
            }
            return engine.stepLap();
        });
    }

    public void triggerFlagChangeSyncForInspection(FlagStatus newFlag) {
        renderSnapshot(engine.changeFlag(newFlag));
    }

    private void handleFlagChange(FlagStatus newFlag) {
        if (newFlag == FlagStatus.RED) {
            pausePlayback();
        }
        if (!replaying && latestRenderedSnapshot != null) {
            recordedActions.add(RecordedAction.flagChange(latestRenderedSnapshot.completedLaps(), newFlag));
        }
        runAsyncEngineAction(() -> engine.changeFlag(newFlag));
    }

    private void handlePitAction() {
        if (latestRenderedSnapshot == null) {
            return;
        }
        CarStateSnapshot target = latestRenderedSnapshot.targetCar();
        int carNum = target.carNumber();
        if (target.hasQueuedPitStop()) {
            if (!replaying) {
                recordedActions.add(RecordedAction.cancelPit(latestRenderedSnapshot.completedLaps(), carNum));
            }
            runAsyncEngineAction(() -> engine.cancelQueuedPitStop(carNum));
        } else {
            TireCompound selected = (TireCompound) cmbPitCompound.getSelectedItem();
            TireCompound chosen = selected != null ? selected : TireCompound.SOFT;
            if (!replaying) {
                recordedActions.add(RecordedAction.queuePit(latestRenderedSnapshot.completedLaps(), carNum, chosen));
            }
            runAsyncEngineAction(() -> engine.queuePitStop(carNum, chosen));
        }
    }

    private void handleSelectTarget(int carNumber) {
        runAsyncEngineAction(() -> engine.selectTargetCar(carNumber));
    }

    private void handleSelectRival(int carNumber) {
        runAsyncEngineAction(() -> engine.selectRivalCar(carNumber));
    }

    private void handleReset(boolean keepRecordedForReplay) {
        pausePlayback();
        finishDialogShown = false;
        if (!keepRecordedForReplay) {
            recordedActions.clear();
            activeReplayQueue = List.of();
            replaying = false;
            replayCursor = 0;
        }
        runAsyncEngineAction(engine::reset);
    }

    private void handleReplay() {
        pausePlayback();
        finishDialogShown = false;
        activeReplayQueue = List.copyOf(recordedActions);
        replayCursor = 0;
        replaying = true;
        runAsyncEngineAction(() -> {
            engine.reset();
            applyReplayActionsForCurrentLap();
            return engine.getSnapshot();
        }, this::startPlayback);
    }

    private void applyReplayActionsForCurrentLap() {
        int currentDone = engine.getSnapshot().completedLaps();
        while (replayCursor < activeReplayQueue.size()
                && activeReplayQueue.get(replayCursor).atCompletedLap() <= currentDone) {
            RecordedAction act = activeReplayQueue.get(replayCursor++);
            switch (act.type()) {
                case FLAG -> engine.changeFlag(act.flag());
                case QUEUE_PIT -> engine.queuePitStop(act.carNumber(), act.compound());
                case CANCEL_PIT -> engine.cancelQueuedPitStop(act.carNumber());
            }
        }
    }

    private void runAsyncEngineAction(Supplier<RaceSnapshot> task) {
        runAsyncEngineAction(task, null);
    }

    private void runAsyncEngineAction(Supplier<RaceSnapshot> task, Runnable afterRender) {
        workerQueue.submit(task, snap -> {
            renderSnapshot(snap);
            if (afterRender != null) {
                afterRender.run();
            }
        });
    }

    private void renderSnapshot(RaceSnapshot snap) {
        this.latestRenderedSnapshot = snap;

        lblCircuit.setText(snap.circuit().displayNameWithSeason().toUpperCase(PT_BR));
        lblLapCounter.setText(snap.finished()
                ? String.format(PT_BR, "FINAL • %d / %d", snap.totalLaps(), snap.totalLaps())
                : String.format(PT_BR, "V%d / %d (%d REST.)",
                        snap.currentLapNumber(), snap.totalLaps(), snap.remainingLaps()));

        FlagStatus flag = snap.flagStatus();
        String flagSymbol = switch (flag) {
            case GREEN -> "● ";
            case VSC -> "◆ ";
            case SC -> "▲ ";
            case RED -> "■ ";
        };
        String neutralSuffix = (flag == FlagStatus.SC || flag == FlagStatus.VSC)
                && snap.neutralizationLapsRemaining() > 0
                ? " (" + snap.neutralizationLapsRemaining() + "v)"
                : "";
        lblFlagBanner.setText(flagSymbol + flag.getNomePtBr().toUpperCase(PT_BR) + neutralSuffix);
        lblFlagBanner.setBackground(PitWallTheme.flagSurfaceColor(flag));
        lblFlagBanner.setForeground(PitWallTheme.flagAccentColor(flag));
        lblFlagBanner.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(PitWallTheme.flagAccentColor(flag), 1),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)));

        String pitSummary = flag == FlagStatus.RED
                ? "Suspensa"
                : String.format(PT_BR, "Pit: %s%s",
                        PrecisionMillis.formatApproxSeconds1(snap.activePitLossMillis()),
                        snap.pitSavingVsGreenMillis() > 0L
                                ? " (-" + PrecisionMillis.formatApproxSeconds1(snap.pitSavingVsGreenMillis()) + ")"
                                : "");
        lblPitCostHeader.setText(pitSummary);

        for (Map.Entry<FlagStatus, JButton> entry : flagButtons.entrySet()) {
            boolean active = entry.getKey() == flag;
            JButton b = entry.getValue();
            b.setBackground(active
                    ? PitWallTheme.flagSurfaceColor(entry.getKey())
                    : PitWallTheme.BG_CARD_ELEVATED);
            b.setForeground(active
                    ? PitWallTheme.flagAccentColor(entry.getKey())
                    : PitWallTheme.TEXT_PRIMARY);
            b.setEnabled(!snap.finished());
        }

        StrategyRecommendation rec = snap.recommendation();
        Color heroAccent = switch (rec.callType()) {
            case BOX_THIS_LAP -> PitWallTheme.ACCENT_EMERALD;
            case PIT_WINDOW_OPEN -> PitWallTheme.ACCENT_AMBER;
            case STAY_OUT -> PitWallTheme.ACCENT_CYAN;
            case RED_FLAG_SUSPENDED -> PitWallTheme.ACCENT_RED;
            case RACE_FINISHED -> PitWallTheme.ACCENT_PURPLE;
        };
        strategyHeroCard.setBorder(PitWallTheme.accentCardBorder(heroAccent));
        lblStrategyHeadline.setText(rec.headlinePtBr());
        lblStrategyHeadline.setForeground(heroAccent);

        long displayDelta = rec.callType() == CallType.STAY_OUT
                ? Math.abs(rec.expectedGainMillis())
                : rec.expectedGainMillis();
        lblStrategyDelta.setText(rec.callType() == CallType.RACE_FINISHED
                ? "P" + snap.targetCar().position()
                : PrecisionMillis.formatSignedSeconds3(
                        rec.callType() == CallType.STAY_OUT ? displayDelta : rec.expectedGainMillis()));
        lblStrategyDelta.setForeground(
                rec.callType() == CallType.RED_FLAG_SUSPENDED ? PitWallTheme.ACCENT_RED
                        : (displayDelta >= 0 ? PitWallTheme.ACCENT_EMERALD : PitWallTheme.ACCENT_AMBER));

        StrategyOption best = rec.bestOption();
        String windowTxt = rec.pitWindowStartLap() > 0
                ? "Janela: V" + rec.pitWindowStartLap() + "–V" + rec.pitWindowEndLap()
                : "Sem parada ótima";
        String rejoinTxt = best != null && !best.stayOut()
                ? "Retorno: P" + best.projectedRejoinPosition()
                        + (best.rejoinInTraffic() ? " (Tráfego)" : " (Ar limpo)")
                : "Posição atual: P" + snap.targetCar().position();
        lblStrategyChips.setText(String.format(PT_BR,
                "%s  •  %s  •  Risco: %s  •  Motor: %.2f ms",
                windowTxt, rejoinTxt, rec.riskLevel().getRotuloPtBr(), rec.computationTimeMicros() / 1000.0));

        txtStrategyExplanation.setText(rec.explanationPtBr());
        txtMathBreakdown.setText(rec.mathBreakdownPtBr());

        if (rec.alerts().isEmpty()) {
            txtAlertsStrip.setText("✓ Sem alertas críticos (compostos FIA e reserva de combustível em conformidade).");
            txtAlertsStrip.setForeground(PitWallTheme.ACCENT_EMERALD);
        } else {
            txtAlertsStrip.setText("⚠ " + String.join("  |  ", rec.alerts()));
            txtAlertsStrip.setForeground(rec.riskLevel() == RiskLevel.CRITICO
                    ? PitWallTheme.ACCENT_RED : PitWallTheme.ACCENT_AMBER);
        }

        CarStateSnapshot target = snap.targetCar();
        if (target.hasQueuedPitStop()) {
            btnPitAction.setText("Cancelar Box (" + target.queuedPitCompound().getCodigoCurto() + ")");
            btnPitAction.setBackground(new Color(0xB9, 0x1C, 0x1C));
            cmbPitCompound.setEnabled(false);
        } else {
            btnPitAction.setText("Confirmar Box");
            btnPitAction.setBackground(new Color(0x02, 0x84, 0xC7));
            cmbPitCompound.setEnabled(!snap.finished());
            if (rec.recommendedCompound() != null) {
                cmbPitCompound.setSelectedItem(rec.recommendedCompound());
            }
        }
        btnPitAction.setEnabled(!snap.finished() && flag != FlagStatus.RED);

        lblTargetTelemetry.setText(String.format(PT_BR,
                "Alvo: P%d #%d %s • %s (%dv) • Comb.: %.2f kg (fim: %.2f kg) • Usados: %s",
                target.position(), target.carNumber(), target.driverCode(),
                target.currentCompound().getNomePtBr(), target.tireAgeLaps(),
                target.fuelRemainingKg(), target.projectedFinishFuelKg(),
                target.usedDryCompounds().stream().map(TireCompound::getCodigoCurto)
                        .reduce((a, b) -> a + "+" + b).orElse("-")));

        UndercutOvercutAnalysis uo = rec.undercutOvercut();
        if (uo == null) {
            lblRivalHeader.setText("UNDERCUT VS OVERCUT");
            lblTacticBadge.setText("—");
            lblUndercutValue.setText("Undercut: —");
            lblOvercutValue.setText("Overcut: —");
            txtRivalExplanation.setText("Selecione um rival na torre de tempos para comparar janelas.");
        } else {
            lblRivalHeader.setText(String.format(PT_BR, "DUELO: %s vs %s (V%d)",
                    uo.targetDriverCode(), uo.rivalDriverCode(), uo.comparisonLap()));
            lblTacticBadge.setText(uo.recommendedTacticPtBr());
            lblTacticBadge.setForeground(uo.trafficCompromised()
                    ? PitWallTheme.ACCENT_AMBER : PitWallTheme.ACCENT_CYAN);
            lblUndercutValue.setText(String.format(PT_BR, "Undercut: %s (%d%%)",
                    PrecisionMillis.formatSignedSeconds3(uo.undercutDeltaMillis()),
                    uo.undercutConfidencePercent()));
            lblUndercutValue.setForeground(uo.undercutDeltaMillis() >= 0
                    ? PitWallTheme.ACCENT_EMERALD : PitWallTheme.ACCENT_RED);
            lblOvercutValue.setText(String.format(PT_BR, "Overcut: %s (%d%%)",
                    PrecisionMillis.formatSignedSeconds3(uo.overcutDeltaMillis()),
                    uo.overcutConfidencePercent()));
            lblOvercutValue.setForeground(uo.overcutDeltaMillis() >= 0
                    ? PitWallTheme.ACCENT_EMERALD : PitWallTheme.ACCENT_RED);
            txtRivalExplanation.setText(uo.explanationPtBr());
        }

        timingTower.updateSnapshot(snap);
        gainChart.updateSnapshot(snap);
        wearChart.updateSnapshot(snap);
        optionsTableModel.setOptions(rec.allOptions());
        eventFeedModel.setEvents(snap.eventFeed());

        if (!snap.eventFeed().isEmpty()) {
            RaceEvent latest = snap.eventFeed().getFirst();
            lblLatestEventTicker.setText(String.format(PT_BR, "[V%d • %s] %s — %s",
                    latest.lap(), latest.category().getRotuloPtBr(), latest.title(), latest.detail()));
        }

        btnStep.setEnabled(!snap.finished() && flag != FlagStatus.RED);
        btnPlayPause.setEnabled(!snap.finished() && flag != FlagStatus.RED);

        if (flag == FlagStatus.RED && playing) {
            pausePlayback();
        }
        if (snap.finished()) {
            pausePlayback();
            replaying = false;
            if (!finishDialogShown && isShowing()) {
                finishDialogShown = true;
                showFinalClassificationDialog(snap);
            }
        }
    }

    private void showFinalClassificationDialog(RaceSnapshot snap) {
        Frame owner = (Frame) SwingUtilities.getWindowAncestor(this);
        JDialog dialog = new JDialog(owner, "Classificação Final — " + snap.circuit().displayNameWithSeason(), true);
        dialog.getContentPane().setBackground(PitWallTheme.BG_CANVAS);
        dialog.setLayout(new BorderLayout(0, 10));

        JPanel header = PitWallTheme.createPanel(PitWallTheme.BG_HEADER);
        header.setLayout(new BorderLayout(0, 4));
        header.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        CarStateSnapshot winner = snap.cars().getFirst();
        CarStateSnapshot target = snap.targetCar();
        header.add(PitWallTheme.createLabel("BANDEIRA QUADRICULADA • " + snap.circuit().displayNameWithSeason().toUpperCase(PT_BR),
                PitWallTheme.FONT_TITLE, PitWallTheme.ACCENT_CYAN), BorderLayout.NORTH);
        header.add(PitWallTheme.createLabel(String.format(PT_BR,
                        "Vencedor: #%d %s (%s)  |  Piloto Alvo: P%d #%d %s (%d parada(s), %.2f kg restantes)",
                        winner.carNumber(), winner.driverName(), winner.teamName(),
                        target.position(), target.carNumber(), target.driverName(),
                        target.pitStopsCompleted(), target.fuelRemainingKg()),
                PitWallTheme.FONT_BODY, PitWallTheme.TEXT_PRIMARY), BorderLayout.SOUTH);

        String[] cols = {"POS", "PILOTO", "EQUIPE", "GAP", "PARADAS", "COMPOSTO", "COMB."};
        Object[][] rows = new Object[snap.cars().size()][cols.length];
        for (int i = 0; i < snap.cars().size(); i++) {
            CarStateSnapshot c = snap.cars().get(i);
            rows[i] = new Object[]{
                    "P" + c.position(),
                    "#" + c.carNumber() + " " + c.driverName(),
                    c.teamName(),
                    c.position() == 1 ? "VENCEDOR" : PrecisionMillis.formatGap(c.gapToLeaderMillis()),
                    c.pitStopsCompleted(),
                    c.currentCompound().getNomePtBr() + " (" + c.tireAgeLaps() + "v)",
                    String.format(PT_BR, "%.2f kg", c.fuelRemainingKg())
            };
        }
        JTable resultTable = new JTable(rows, cols) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        styleAnalyticsTable(resultTable);
        JScrollPane scroll = new JScrollPane(resultTable);
        PitWallTheme.styleScrollPane(scroll);
        scroll.setPreferredSize(new Dimension(760, 380));

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8));
        footer.setBackground(PitWallTheme.BG_HEADER);
        JButton btnReplayDlg = PitWallTheme.createPrimaryButton("⟳ Assistir Replay");
        btnReplayDlg.addActionListener(e -> {
            dialog.dispose();
            handleReplay();
        });
        JButton btnResetDlg = PitWallTheme.createSecondaryButton("↺ Reiniciar");
        btnResetDlg.addActionListener(e -> {
            dialog.dispose();
            handleReset(false);
        });
        JButton btnClose = PitWallTheme.createSecondaryButton("Fechar");
        btnClose.addActionListener(e -> dialog.dispose());
        footer.add(btnReplayDlg);
        footer.add(btnResetDlg);
        footer.add(btnClose);

        dialog.add(header, BorderLayout.NORTH);
        dialog.add(scroll, BorderLayout.CENTER);
        dialog.add(footer, BorderLayout.SOUTH);
        dialog.pack();
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    public void shutdownResources() {
        pausePlayback();
        workerQueue.shutdown();
    }

    public boolean isTimerRunning() {
        return playbackTimer != null && playbackTimer.isRunning();
    }

    public boolean isWorkerPoolShutdown() {
        return workerQueue.isShutdown();
    }

    public RaceSnapshot getCurrentSnapshot() {
        return latestRenderedSnapshot;
    }

    private static void configureWrappedArea(JTextArea area, java.awt.Font font, Color fg) {
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setOpaque(false);
        area.setFont(font);
        area.setForeground(fg);
        area.setBorder(null);
        area.setAlignmentX(LEFT_ALIGNMENT);
    }

    private static final class DarkPitWallTabbedPaneUI extends BasicTabbedPaneUI {
        @Override
        protected void installDefaults() {
            super.installDefaults();
            tabAreaInsets = new Insets(2, 0, 0, 0);
            contentBorderInsets = new Insets(1, 0, 0, 0);
        }

        @Override
        protected void paintTabBackground(Graphics g, int tabPlacement, int tabIndex,
                                          int x, int y, int w, int h, boolean isSelected) {
            g.setColor(isSelected ? PitWallTheme.BG_CARD_ELEVATED : PitWallTheme.BG_HEADER);
            g.fillRect(x, y, w, h);
            if (isSelected) {
                g.setColor(PitWallTheme.ACCENT_CYAN);
                g.fillRect(x, y, w, 2);
            }
        }

        @Override
        protected void paintTabBorder(Graphics g, int tabPlacement, int tabIndex,
                                      int x, int y, int w, int h, boolean isSelected) {
            g.setColor(PitWallTheme.BORDER_SUBTLE);
            g.drawRect(x, y, w - 1, h - 1);
        }

        @Override
        protected void paintContentBorder(Graphics g, int tabPlacement, int selectedIndex) {
            g.setColor(PitWallTheme.BORDER_SUBTLE);
            int y = calculateTabAreaHeight(tabPlacement, runCount, maxTabHeight);
            g.drawLine(0, y, tabPane.getWidth(), y);
        }

        @Override
        protected void paintFocusIndicator(Graphics g, int tabPlacement, Rectangle[] rects,
                                           int tabIndex, Rectangle iconRect, Rectangle textRect, boolean isSelected) {
            // Sem anel pontilhado padrão
        }
    }

    private static final class CompoundComboRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(
                JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
            super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
            setBackground(isSelected ? PitWallTheme.BG_ROW_TARGET : PitWallTheme.BG_INPUT);
            setForeground(PitWallTheme.TEXT_PRIMARY);
            if (value instanceof TireCompound c) {
                setIcon(new CompoundIcon(c, 16));
                setText(c.getNomePtBr());
            }
            return this;
        }
    }

    private static final class OptionsTableModel extends AbstractTableModel {
        private static final String[] COLS = {
                "ESTRATÉGIA", "STATUS", "GANHO PNEU", "PERDA PIT", "TRÁFEGO", "SALDO VS FICAR", "RETORNO"
        };
        private List<StrategyOption> options = List.of();

        void setOptions(List<StrategyOption> options) {
            this.options = options;
            fireTableDataChanged();
        }

        @Override
        public int getRowCount() {
            return options.size();
        }

        @Override
        public int getColumnCount() {
            return COLS.length;
        }

        @Override
        public String getColumnName(int column) {
            return COLS[column];
        }

        @Override
        public Object getValueAt(int row, int col) {
            StrategyOption o = options.get(row);
            return switch (col) {
                case 0 -> o.labelPtBr();
                case 1 -> o.legal() ? "LEGAL" : "ILEGAL";
                case 2 -> o.stayOut() ? "—" : PrecisionMillis.formatSignedSeconds3(o.tirePaceGainMillis());
                case 3 -> o.stayOut() ? "0,000 s" : "-" + PrecisionMillis.formatExactSeconds3(o.pitLossCostMillis());
                case 4 -> PrecisionMillis.formatSignedSeconds3(-o.trafficLossMillis());
                case 5 -> o.stayOut() ? "Referência" : PrecisionMillis.formatSignedSeconds3(o.deltaVsStayOutMillis());
                case 6 -> "P" + o.projectedRejoinPosition() + (o.rejoinInTraffic() ? " (Tráf.)" : "");
                default -> "";
            };
        }
    }

    private static final class EventFeedTableModel extends AbstractTableModel {
        private static final String[] COLS = {"VOLTA", "CATEGORIA", "EVENTO", "DETALHES"};
        private List<RaceEvent> events = List.of();

        void setEvents(List<RaceEvent> events) {
            this.events = events;
            fireTableDataChanged();
        }

        @Override
        public int getRowCount() {
            return events.size();
        }

        @Override
        public int getColumnCount() {
            return COLS.length;
        }

        @Override
        public String getColumnName(int column) {
            return COLS[column];
        }

        @Override
        public Object getValueAt(int row, int col) {
            RaceEvent ev = events.get(row);
            return switch (col) {
                case 0 -> "V" + ev.lap();
                case 1 -> ev.category().getRotuloPtBr();
                case 2 -> ev.title();
                case 3 -> ev.detail();
                default -> "";
            };
        }
    }

    private record RecordedAction(int atCompletedLap, ActionType type, FlagStatus flag, int carNumber, TireCompound compound) {
        enum ActionType { FLAG, QUEUE_PIT, CANCEL_PIT }

        static RecordedAction flagChange(int lap, FlagStatus flag) {
            return new RecordedAction(lap, ActionType.FLAG, flag, 0, null);
        }

        static RecordedAction queuePit(int lap, int carNumber, TireCompound compound) {
            return new RecordedAction(lap, ActionType.QUEUE_PIT, null, carNumber, compound);
        }

        static RecordedAction cancelPit(int lap, int carNumber) {
            return new RecordedAction(lap, ActionType.CANCEL_PIT, null, carNumber, null);
        }
    }
}
