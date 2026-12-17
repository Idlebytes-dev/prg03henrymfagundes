package br.com.ifba.simulacao.view;

import br.com.ifba.sessao.estado.FlagStatus;
import br.com.ifba.simulacao.circuito.CircuitCatalog;
import br.com.ifba.simulacao.circuito.CircuitProfile;
import br.com.ifba.simulacao.fisica.FuelPhysicsModel;
import br.com.ifba.simulacao.fisica.PrecisionMillis;
import br.com.ifba.simulacao.modelo.DriverProfile;
import br.com.ifba.simulacao.motor.ScenarioCatalog;
import br.com.ifba.simulacao.motor.ScenarioPreset;
import br.com.ifba.simulacao.motor.SimulationConfig;
import br.com.ifba.simulacao.motor.SimulationConfig.GridLayoutProfile;
import br.com.ifba.simulacao.motor.SimulationValidator;
import br.com.ifba.simulacao.pneu.TireCompound;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.ScrollPaneConstants;
import javax.swing.Scrollable;
import javax.swing.SpinnerNumberModel;

/**
 * Painel de configuração "Nova Simulação" em português do Brasil (desacoplado de JFrame).
 */
public final class NovaSimulacaoPanel extends JPanel {

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");

    private final CircuitCatalog circuitCatalog;
    private final ScenarioCatalog scenarioCatalog;
    private final Runnable onOpenUsers;
    private final Runnable onOpenProfiles;
    private final Runnable onOpenHistory;
    private final Consumer<SimulationConfig> onLaunchSimulation;
    private final boolean offlineMode;

    private ScenarioPreset activePreset;
    private boolean updatingControls = false;
    private int lastKnownRemainingLaps = 10;

    private final Map<String, JPanel> presetCards = new LinkedHashMap<>();

    private final JComboBox<CircuitProfile> cmbCircuit = new JComboBox<>();
    private final JLabel lblCircuitMeta = PitWallTheme.createLabel("", PitWallTheme.FONT_CAPTION, PitWallTheme.TEXT_PRIMARY);
    private final JTextArea txtPitLossSummary = createWrappedDisplayArea(PitWallTheme.FONT_MONO_SM, PitWallTheme.ACCENT_CYAN);
    private final JTextArea txtProvenanceNote = createWrappedDisplayArea(PitWallTheme.FONT_CAPTION, PitWallTheme.TEXT_MUTED);
    private final JSpinner spnGreenPit = new JSpinner(new SpinnerNumberModel(20.800, 8.0, 45.0, 0.1));
    private final JSpinner spnVscPit = new JSpinner(new SpinnerNumberModel(13.416, 4.0, 45.0, 0.1));
    private final JSpinner spnScPit = new JSpinner(new SpinnerNumberModel(11.378, 4.0, 45.0, 0.1));
    private final JSpinner spnServiceSec = new JSpinner(new SpinnerNumberModel(2.400, 1.5, 15.0, 0.1));

    private final JComboBox<DriverProfile> cmbTargetDriver = new JComboBox<>();
    private final JComboBox<DriverProfile> cmbRivalDriver = new JComboBox<>();
    private final JSpinner spnStartLap = new JSpinner(new SpinnerNumberModel(62, 1, 71, 1));
    private final JLabel lblRemainingLaps = PitWallTheme.createLabel("", PitWallTheme.FONT_MONO_MD, PitWallTheme.ACCENT_CYAN);
    private final JComboBox<TireCompound> cmbCurrentCompound = new JComboBox<>(TireCompound.values());
    private final JSpinner spnTireAge = new JSpinner(new SpinnerNumberModel(17, 0, 60, 1));
    private final JCheckBox chkPriorSoft = createDarkCheckBox("Macio (S)");
    private final JCheckBox chkPriorMedium = createDarkCheckBox("Médio (M)");
    private final JCheckBox chkPriorHard = createDarkCheckBox("Duro (H)");
    private final JSpinner spnFuelKg = new JSpinner(new SpinnerNumberModel(22.0, 0.5, 115.0, 0.5));
    private final JLabel lblFuelEstimate = PitWallTheme.createLabel("", PitWallTheme.FONT_CAPTION, PitWallTheme.ACCENT_EMERALD);
    private final JSpinner spnGapAheadSec = new JSpinner(new SpinnerNumberModel(4.2, 0.0, 180.0, 0.1));
    private final JSpinner spnRivalGapSec = new JSpinner(new SpinnerNumberModel(4.2, -180.0, 180.0, 0.1));
    private final JComboBox<FlagStatus> cmbFlag = new JComboBox<>(FlagStatus.values());
    private final JSpinner spnNeutralLaps = new JSpinner(new SpinnerNumberModel(0, 0, 15, 1));
    private final JComboBox<String> cmbSpeed = new JComboBox<>(new String[]{"0,5x", "1x", "2x", "4x"});
    private final JComboBox<String> cmbMode = new JComboBox<>(new String[]{
            "Ar Limpo de Referência (desgaste 1,00x)",
            "Corrida Completa (tráfego + abrasividade do circuito)"
    });

    private final JLabel lblValidation = PitWallTheme.createLabel("", PitWallTheme.FONT_CAPTION, PitWallTheme.ACCENT_EMERALD);
    private final JButton btnStart = PitWallTheme.createSuccessButton("▶ Iniciar Simulação no Pit-Wall");

    public NovaSimulacaoPanel(
            CircuitCatalog circuitCatalog,
            Runnable onOpenUsers,
            Runnable onOpenProfiles,
            Consumer<SimulationConfig> onLaunchSimulation,
            boolean offlineMode) {
        this(circuitCatalog, onOpenUsers, onOpenProfiles, null, onLaunchSimulation, offlineMode);
    }

    public NovaSimulacaoPanel(
            CircuitCatalog circuitCatalog,
            Runnable onOpenUsers,
            Runnable onOpenProfiles,
            Runnable onOpenHistory,
            Consumer<SimulationConfig> onLaunchSimulation,
            boolean offlineMode) {
        this.circuitCatalog = circuitCatalog;
        this.scenarioCatalog = new ScenarioCatalog(circuitCatalog);
        this.onOpenUsers = onOpenUsers;
        this.onOpenProfiles = onOpenProfiles;
        this.onOpenHistory = onOpenHistory;
        this.onLaunchSimulation = onLaunchSimulation;
        this.offlineMode = offlineMode;

        setBackground(PitWallTheme.BG_CANVAS);
        setOpaque(true);
        setLayout(new BorderLayout(0, 8));

        populateComboData();
        add(buildHeaderBar(), BorderLayout.NORTH);
        add(buildBody(), BorderLayout.CENTER);
        add(buildFooterBar(), BorderLayout.SOUTH);

        attachValidationListeners();
        applyPreset(scenarioCatalog.defaultPreset());
    }

    private void populateComboData() {
        for (CircuitProfile c : circuitCatalog.listAll()) {
            cmbCircuit.addItem(c);
        }
        for (DriverProfile d : DriverProfile.defaultGrid()) {
            cmbTargetDriver.addItem(d);
            cmbRivalDriver.addItem(d);
        }
        cmbCircuit.setRenderer(new DarkComboRenderer<CircuitProfile>(
                c -> c.displayNameWithSeason() + " — " + c.totalLaps() + " voltas (" + c.country() + ")"));
        cmbTargetDriver.setRenderer(new DarkComboRenderer<>(DriverProfile::displayLabel));
        cmbRivalDriver.setRenderer(new DarkComboRenderer<>(DriverProfile::displayLabel));
        cmbFlag.setRenderer(new DarkComboRenderer<>(FlagStatus::getNomePtBr));
        cmbCurrentCompound.setRenderer(new DefaultListCellRenderer() {
            @Override
            public java.awt.Component getListCellRendererComponent(
                    JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                setBackground(isSelected ? PitWallTheme.BG_ROW_TARGET : PitWallTheme.BG_INPUT);
                setForeground(PitWallTheme.TEXT_PRIMARY);
                if (value instanceof TireCompound tc) {
                    setIcon(new CompoundIcon(tc, 16));
                    setText(tc.getNomePtBr() + " (" + tc.getCodigoCurto() + ")");
                }
                return this;
            }
        });
    }

    private JPanel buildHeaderBar() {
        JPanel header = new JPanel(new BorderLayout(12, 0));
        header.setBackground(PitWallTheme.BG_HEADER);
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, PitWallTheme.BORDER_SUBTLE),
                BorderFactory.createEmptyBorder(10, 16, 10, 16)));

        JPanel brand = new JPanel();
        brand.setLayout(new BoxLayout(brand, BoxLayout.Y_AXIS));
        brand.setOpaque(false);
        brand.add(PitWallTheme.createLabel("APEXOPTIMA • NOVA SIMULAÇÃO DE ESTRATÉGIA F1",
                PitWallTheme.FONT_TITLE, PitWallTheme.TEXT_PRIMARY));
        brand.add(PitWallTheme.createLabel(
                "Simulação determinística de 20 carros • Degradação não-linear BR-STR-03 • Estados de pista e calibração por circuito",
                PitWallTheme.FONT_CAPTION, PitWallTheme.TEXT_SECONDARY));

        JPanel rightActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rightActions.setOpaque(false);
        JLabel modeBadge = PitWallTheme.createLabel(
                offlineMode ? "● MODO DEMONSTRAÇÃO OFFLINE" : "● SESSÃO AUTENTICADA",
                PitWallTheme.FONT_BADGE,
                offlineMode ? PitWallTheme.ACCENT_AMBER : PitWallTheme.ACCENT_EMERALD);
        modeBadge.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 8));
        rightActions.add(modeBadge);

        if (onOpenHistory != null) {
            JButton btnHist = PitWallTheme.createSecondaryButton("Histórico DB");
            btnHist.addActionListener(e -> onOpenHistory.run());
            rightActions.add(btnHist);
        }
        if (onOpenUsers != null) {
            JButton btnUsers = PitWallTheme.createSecondaryButton("Gestão de Usuários");
            btnUsers.addActionListener(e -> onOpenUsers.run());
            rightActions.add(btnUsers);
        }
        if (onOpenProfiles != null) {
            JButton btnProfiles = PitWallTheme.createSecondaryButton("Perfis");
            btnProfiles.addActionListener(e -> onOpenProfiles.run());
            rightActions.add(btnProfiles);
        }

        header.add(brand, BorderLayout.WEST);
        header.add(rightActions, BorderLayout.EAST);
        return header;
    }

    private JPanel buildBody() {
        JPanel body = new JPanel(new GridLayout(1, 2, 12, 0));
        body.setBackground(PitWallTheme.BG_CANVAS);
        body.setBorder(BorderFactory.createEmptyBorder(4, 14, 4, 14));

        body.add(buildLeftColumn());
        body.add(buildRightColumn());
        return body;
    }

    private JPanel buildLeftColumn() {
        JPanel col = new JPanel(new BorderLayout(0, 8));
        col.setOpaque(false);

        JPanel presetsPanel = PitWallTheme.createPanel(PitWallTheme.BG_PANEL);
        presetsPanel.setLayout(new BorderLayout(0, 6));
        presetsPanel.setBorder(PitWallTheme.cardBorder());
        presetsPanel.add(PitWallTheme.createLabel("1. CENÁRIOS PRÉ-DEFINIDOS E REPRODUZÍVEIS",
                PitWallTheme.FONT_SECTION, PitWallTheme.ACCENT_CYAN), BorderLayout.NORTH);

        JPanel cardsList = new ViewportWidthPanel();
        cardsList.setLayout(new BoxLayout(cardsList, BoxLayout.Y_AXIS));
        cardsList.setBackground(PitWallTheme.BG_PANEL);
        for (ScenarioPreset preset : scenarioCatalog.listAll()) {
            JPanel card = createPresetCard(preset);
            presetCards.put(preset.id(), card);
            cardsList.add(card);
            cardsList.add(Box.createVerticalStrut(6));
        }
        JScrollPane presetScroll = new JScrollPane(cardsList);
        PitWallTheme.styleScrollPane(presetScroll);
        presetScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        presetScroll.setBorder(null);
        presetsPanel.add(presetScroll, BorderLayout.CENTER);

        JPanel circuitPanel = PitWallTheme.createPanel(PitWallTheme.BG_PANEL);
        circuitPanel.setLayout(new BorderLayout(0, 6));
        circuitPanel.setBorder(PitWallTheme.cardBorder());

        JPanel circuitTop = new JPanel(new BorderLayout(8, 0));
        circuitTop.setOpaque(false);
        circuitTop.add(PitWallTheme.createLabel("2. CIRCUITO E CALIBRAÇÃO DE PIT LANE",
                PitWallTheme.FONT_SECTION, PitWallTheme.ACCENT_CYAN), BorderLayout.WEST);
        JButton btnRestoreCalib = PitWallTheme.createSecondaryButton("Restaurar Pista");
        btnRestoreCalib.setMargin(new Insets(3, 8, 3, 8));
        btnRestoreCalib.addActionListener(e -> {
            CircuitProfile selected = (CircuitProfile) cmbCircuit.getSelectedItem();
            if (selected != null) {
                loadCircuitPitDefaults(selected);
                revalidateInputs();
            }
        });
        circuitTop.add(btnRestoreCalib, BorderLayout.EAST);

        JPanel circuitBody = new JPanel();
        circuitBody.setLayout(new BoxLayout(circuitBody, BoxLayout.Y_AXIS));
        circuitBody.setOpaque(false);

        PitWallTheme.styleInput(cmbCircuit);
        cmbCircuit.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        cmbCircuit.setAlignmentX(LEFT_ALIGNMENT);
        lblCircuitMeta.setAlignmentX(LEFT_ALIGNMENT);
        txtPitLossSummary.setAlignmentX(LEFT_ALIGNMENT);
        txtProvenanceNote.setAlignmentX(LEFT_ALIGNMENT);

        circuitBody.add(cmbCircuit);
        circuitBody.add(Box.createVerticalStrut(5));
        circuitBody.add(lblCircuitMeta);
        circuitBody.add(Box.createVerticalStrut(3));
        circuitBody.add(txtPitLossSummary);
        circuitBody.add(Box.createVerticalStrut(2));
        circuitBody.add(txtProvenanceNote);
        circuitBody.add(Box.createVerticalStrut(6));

        JPanel overrideGrid = new JPanel(new GridLayout(2, 4, 6, 4));
        overrideGrid.setOpaque(false);
        overrideGrid.setAlignmentX(LEFT_ALIGNMENT);
        configureDecimalSpinner(spnGreenPit, "0.000");
        configureDecimalSpinner(spnVscPit, "0.000");
        configureDecimalSpinner(spnScPit, "0.000");
        configureDecimalSpinner(spnServiceSec, "0.000");

        overrideGrid.add(PitWallTheme.createLabel("Pit Verde (s)", PitWallTheme.FONT_CAPTION, PitWallTheme.TEXT_SECONDARY));
        overrideGrid.add(PitWallTheme.createLabel("Pit VSC est. (s)", PitWallTheme.FONT_CAPTION, PitWallTheme.TEXT_SECONDARY));
        overrideGrid.add(PitWallTheme.createLabel("Pit SC est. (s)", PitWallTheme.FONT_CAPTION, PitWallTheme.TEXT_SECONDARY));
        overrideGrid.add(PitWallTheme.createLabel("Serviço incl. (s)", PitWallTheme.FONT_CAPTION, PitWallTheme.TEXT_SECONDARY));
        overrideGrid.add(spnGreenPit);
        overrideGrid.add(spnVscPit);
        overrideGrid.add(spnScPit);
        overrideGrid.add(spnServiceSec);

        circuitBody.add(overrideGrid);

        circuitPanel.add(circuitTop, BorderLayout.NORTH);
        circuitPanel.add(circuitBody, BorderLayout.CENTER);

        col.add(presetsPanel, BorderLayout.CENTER);
        col.add(circuitPanel, BorderLayout.SOUTH);
        return col;
    }

    private JPanel createPresetCard(ScenarioPreset preset) {
        JPanel card = PitWallTheme.createPanel(PitWallTheme.BG_CARD);
        card.setLayout(new BorderLayout(4, 3));
        card.setBorder(PitWallTheme.cardBorder());
        card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 96));

        JPanel top = new JPanel(new BorderLayout(8, 0));
        top.setOpaque(false);
        top.add(PitWallTheme.createLabel(preset.titlePtBr(), PitWallTheme.FONT_BODY_BOLD, PitWallTheme.TEXT_PRIMARY),
                BorderLayout.CENTER);
        JLabel badge = PitWallTheme.createLabel(preset.categoryBadgePtBr(), PitWallTheme.FONT_BADGE, PitWallTheme.ACCENT_AMBER);
        top.add(badge, BorderLayout.EAST);

        JTextArea summary = createWrappedDisplayArea(PitWallTheme.FONT_CAPTION, PitWallTheme.TEXT_SECONDARY);
        summary.setText(preset.shortSummaryPtBr());
        summary.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        JTextArea insight = createWrappedDisplayArea(PitWallTheme.FONT_CAPTION, PitWallTheme.ACCENT_EMERALD);
        insight.setText("→ " + preset.expectedInsightPtBr());
        insight.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        card.add(top, BorderLayout.NORTH);
        card.add(summary, BorderLayout.CENTER);
        card.add(insight, BorderLayout.SOUTH);

        MouseAdapter click = new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                applyPreset(preset);
            }
        };
        card.addMouseListener(click);
        top.addMouseListener(click);
        summary.addMouseListener(click);
        insight.addMouseListener(click);
        return card;
    }

    private JPanel buildRightColumn() {
        JPanel panel = PitWallTheme.createPanel(PitWallTheme.BG_PANEL);
        panel.setLayout(new BorderLayout(0, 8));
        panel.setBorder(PitWallTheme.cardBorder());

        panel.add(PitWallTheme.createLabel("3. CONFIGURAÇÃO PERSONALIZADA DA CORRIDA",
                PitWallTheme.FONT_SECTION, PitWallTheme.ACCENT_CYAN), BorderLayout.NORTH);

        JPanel form = new ViewportWidthPanel();
        form.setLayout(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(4, 4, 4, 4);
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.anchor = GridBagConstraints.WEST;

        PitWallTheme.styleInput(cmbTargetDriver);
        PitWallTheme.styleInput(cmbRivalDriver);
        cmbTargetDriver.setPreferredSize(new Dimension(280, 28));
        cmbRivalDriver.setPreferredSize(new Dimension(280, 28));
        PitWallTheme.styleInput(spnStartLap);
        PitWallTheme.styleInput(cmbCurrentCompound);
        PitWallTheme.styleInput(spnTireAge);
        PitWallTheme.styleInput(spnFuelKg);
        PitWallTheme.styleInput(spnGapAheadSec);
        PitWallTheme.styleInput(spnRivalGapSec);
        PitWallTheme.styleInput(cmbFlag);
        PitWallTheme.styleInput(spnNeutralLaps);
        PitWallTheme.styleInput(cmbSpeed);
        PitWallTheme.styleInput(cmbMode);
        cmbMode.setPreferredSize(new Dimension(270, 28));

        configureDecimalSpinner(spnFuelKg, "0.00");
        configureDecimalSpinner(spnGapAheadSec, "0.00");
        configureDecimalSpinner(spnRivalGapSec, "0.00");

        int row = 0;
        addFormRow(form, gc, row++, "Piloto Alvo:", cmbTargetDriver);
        addFormRow(form, gc, row++, "Rival Direto:", cmbRivalDriver);

        JPanel lapRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        lapRow.setOpaque(false);
        spnStartLap.setPreferredSize(new Dimension(78, 28));
        lapRow.add(spnStartLap);
        lapRow.add(lblRemainingLaps);
        addFormRow(form, gc, row++, "Volta Inicial:", lapRow);

        JPanel tireRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        tireRow.setOpaque(false);
        cmbCurrentCompound.setPreferredSize(new Dimension(145, 28));
        spnTireAge.setPreferredSize(new Dimension(74, 28));
        tireRow.add(cmbCurrentCompound);
        tireRow.add(PitWallTheme.createLabel("Idade (voltas):", PitWallTheme.FONT_CAPTION, PitWallTheme.TEXT_SECONDARY));
        tireRow.add(spnTireAge);
        addFormRow(form, gc, row++, "Pneu Atual:", tireRow);

        JPanel priorRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        priorRow.setOpaque(false);
        priorRow.add(chkPriorSoft);
        priorRow.add(chkPriorMedium);
        priorRow.add(chkPriorHard);
        addFormRow(form, gc, row++, "Compostos Prévios:", priorRow);

        JPanel fuelRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        fuelRow.setOpaque(false);
        spnFuelKg.setPreferredSize(new Dimension(88, 28));
        fuelRow.add(spnFuelKg);
        fuelRow.add(lblFuelEstimate);
        addFormRow(form, gc, row++, "Combustível (kg):", fuelRow);

        JPanel gapRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        gapRow.setOpaque(false);
        spnGapAheadSec.setPreferredSize(new Dimension(78, 28));
        spnRivalGapSec.setPreferredSize(new Dimension(78, 28));
        gapRow.add(PitWallTheme.createLabel("À frente (s):", PitWallTheme.FONT_CAPTION, PitWallTheme.TEXT_SECONDARY));
        gapRow.add(spnGapAheadSec);
        gapRow.add(PitWallTheme.createLabel("Gap rival (s):", PitWallTheme.FONT_CAPTION, PitWallTheme.TEXT_SECONDARY));
        gapRow.add(spnRivalGapSec);
        addFormRow(form, gc, row++, "Intervalos:", gapRow);

        JPanel flagRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        flagRow.setOpaque(false);
        cmbFlag.setPreferredSize(new Dimension(160, 28));
        spnNeutralLaps.setPreferredSize(new Dimension(64, 28));
        flagRow.add(cmbFlag);
        flagRow.add(PitWallTheme.createLabel("Voltas SC/VSC:", PitWallTheme.FONT_CAPTION, PitWallTheme.TEXT_SECONDARY));
        flagRow.add(spnNeutralLaps);
        addFormRow(form, gc, row++, "Bandeira Inicial:", flagRow);

        JPanel speedRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        speedRow.setOpaque(false);
        cmbSpeed.setPreferredSize(new Dimension(72, 28));
        cmbSpeed.setSelectedIndex(1);
        speedRow.add(cmbSpeed);
        speedRow.add(PitWallTheme.createLabel("Física:", PitWallTheme.FONT_CAPTION, PitWallTheme.TEXT_SECONDARY));
        speedRow.add(cmbMode);
        addFormRow(form, gc, row++, "Velocidade / Modo:", speedRow);

        gc.gridx = 0;
        gc.gridy = row;
        gc.weighty = 1.0;
        form.add(Box.createVerticalGlue(), gc);

        JScrollPane formScroll = new JScrollPane(form);
        PitWallTheme.styleScrollPane(formScroll);
        formScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        formScroll.setBorder(null);

        JPanel validationBox = PitWallTheme.createPanel(PitWallTheme.BG_CARD);
        validationBox.setLayout(new BorderLayout());
        validationBox.setBorder(PitWallTheme.cardBorder());
        validationBox.add(lblValidation, BorderLayout.CENTER);

        panel.add(formScroll, BorderLayout.CENTER);
        panel.add(validationBox, BorderLayout.SOUTH);
        return panel;
    }

    private void addFormRow(JPanel form, GridBagConstraints gc, int row, String label, java.awt.Component comp) {
        gc.gridy = row;
        gc.gridx = 0;
        gc.weightx = 0.0;
        gc.weighty = 0.0;
        form.add(PitWallTheme.createLabel(label, PitWallTheme.FONT_BODY_BOLD, PitWallTheme.TEXT_SECONDARY), gc);

        gc.gridx = 1;
        gc.weightx = 1.0;
        form.add(comp, gc);
    }

    private JPanel buildFooterBar() {
        JPanel footer = new JPanel(new BorderLayout(10, 0));
        footer.setBackground(PitWallTheme.BG_HEADER);
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, PitWallTheme.BORDER_SUBTLE),
                BorderFactory.createEmptyBorder(10, 16, 10, 16)));

        footer.add(PitWallTheme.createLabel(
                "Todas as recomendações são calculadas em tempo real a partir das equações do SRS (BR-SPT-01..03, BR-STR-02..04).",
                PitWallTheme.FONT_CAPTION, PitWallTheme.TEXT_MUTED), BorderLayout.WEST);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setOpaque(false);
        JButton btnResetScenario = PitWallTheme.createSecondaryButton("↺ Restaurar Cenário");
        btnResetScenario.addActionListener(e -> {
            if (activePreset != null) {
                applyPreset(activePreset);
            }
        });
        btnStart.addActionListener(e -> handleLaunchClick());
        buttons.add(btnResetScenario);
        buttons.add(btnStart);

        footer.add(buttons, BorderLayout.EAST);
        return footer;
    }

    private void attachValidationListeners() {
        cmbCircuit.addActionListener(e -> {
            if (updatingControls) {
                return;
            }
            CircuitProfile selected = (CircuitProfile) cmbCircuit.getSelectedItem();
            if (selected != null) {
                updatingControls = true;
                try {
                    int preservedRemaining = Math.max(1, Math.min(lastKnownRemainingLaps, selected.totalLaps()));
                    int newStartLap = Math.max(1, selected.totalLaps() - preservedRemaining + 1);
                    spnStartLap.setModel(new SpinnerNumberModel(newStartLap, 1, selected.totalLaps(), 1));
                    PitWallTheme.styleInput(spnStartLap);
                    loadCircuitPitDefaults(selected);
                } finally {
                    updatingControls = false;
                }
                revalidateInputs();
            }
        });

        spnStartLap.addChangeListener(e -> {
            if (!updatingControls) {
                CircuitProfile c = (CircuitProfile) cmbCircuit.getSelectedItem();
                if (c != null) {
                    int startLap = ((Number) spnStartLap.getValue()).intValue();
                    lastKnownRemainingLaps = Math.max(1, c.totalLaps() - (startLap - 1));
                }
                revalidateInputs();
            }
        });

        Runnable listener = () -> {
            if (!updatingControls) {
                revalidateInputs();
            }
        };

        cmbTargetDriver.addActionListener(e -> listener.run());
        cmbRivalDriver.addActionListener(e -> listener.run());
        cmbCurrentCompound.addActionListener(e -> listener.run());
        cmbFlag.addActionListener(e -> listener.run());
        cmbMode.addActionListener(e -> listener.run());
        spnTireAge.addChangeListener(e -> listener.run());
        spnFuelKg.addChangeListener(e -> listener.run());
        spnGapAheadSec.addChangeListener(e -> listener.run());
        spnRivalGapSec.addChangeListener(e -> listener.run());
        spnNeutralLaps.addChangeListener(e -> listener.run());
        spnGreenPit.addChangeListener(e -> listener.run());
        spnVscPit.addChangeListener(e -> listener.run());
        spnScPit.addChangeListener(e -> listener.run());
        spnServiceSec.addChangeListener(e -> listener.run());
        chkPriorSoft.addActionListener(e -> listener.run());
        chkPriorMedium.addActionListener(e -> listener.run());
        chkPriorHard.addActionListener(e -> listener.run());
    }

    public void applyPreset(ScenarioPreset preset) {
        this.activePreset = preset;
        SimulationConfig cfg = preset.defaultConfig();
        updatingControls = true;
        try {
            for (Map.Entry<String, JPanel> entry : presetCards.entrySet()) {
                boolean selected = entry.getKey().equals(preset.id());
                entry.getValue().setBorder(selected
                        ? PitWallTheme.accentCardBorder(PitWallTheme.ACCENT_CYAN)
                        : PitWallTheme.cardBorder());
                entry.getValue().setBackground(selected ? PitWallTheme.BG_CARD_ELEVATED : PitWallTheme.BG_CARD);
            }

            selectCircuitById(cfg.circuit().id());
            loadCircuitPitDefaults(cfg.circuit());
            lastKnownRemainingLaps = cfg.remainingLaps();

            int startLap = Math.min(cfg.circuit().totalLaps(), cfg.completedLaps() + 1);
            spnStartLap.setModel(new SpinnerNumberModel(startLap, 1, cfg.circuit().totalLaps(), 1));
            PitWallTheme.styleInput(spnStartLap);

            selectDriverInCombo(cmbTargetDriver, cfg.targetCarNumber());
            selectDriverInCombo(cmbRivalDriver, cfg.rivalCarNumber());
            cmbCurrentCompound.setSelectedItem(cfg.targetCompound());
            spnTireAge.setValue(cfg.targetTireAgeLaps());

            chkPriorSoft.setSelected(cfg.targetPriorCompounds().contains(TireCompound.SOFT));
            chkPriorMedium.setSelected(cfg.targetPriorCompounds().contains(TireCompound.MEDIUM));
            chkPriorHard.setSelected(cfg.targetPriorCompounds().contains(TireCompound.HARD));

            spnFuelKg.setValue(cfg.targetFuelKg());
            spnGapAheadSec.setValue(cfg.targetGapToAheadMillis() / 1000.0);
            spnRivalGapSec.setValue(cfg.rivalGapToTargetMillis() / 1000.0);
            cmbFlag.setSelectedItem(cfg.initialFlag());
            spnNeutralLaps.setValue(cfg.initialNeutralizationLaps());
            spnServiceSec.setValue(cfg.customServiceMillis() / 1000.0);
            cmbMode.setSelectedIndex(cfg.cleanAirReferenceMode() ? 0 : 1);
        } finally {
            updatingControls = false;
        }
        revalidateInputs();
    }

    private void selectCircuitById(String circuitId) {
        for (int i = 0; i < cmbCircuit.getItemCount(); i++) {
            if (cmbCircuit.getItemAt(i).id().equals(circuitId)) {
                cmbCircuit.setSelectedIndex(i);
                return;
            }
        }
    }

    private void selectDriverInCombo(JComboBox<DriverProfile> combo, int carNumber) {
        for (int i = 0; i < combo.getItemCount(); i++) {
            if (combo.getItemAt(i).carNumber() == carNumber) {
                combo.setSelectedIndex(i);
                return;
            }
        }
    }

    private void loadCircuitPitDefaults(CircuitProfile c) {
        spnGreenPit.setValue(c.greenPitLossMillis() / 1000.0);
        spnVscPit.setValue(c.vscPitLossMillis() / 1000.0);
        spnScPit.setValue(c.scPitLossMillis() / 1000.0);
        spnServiceSec.setValue(c.baselineServiceMillis() / 1000.0);
    }

    public SimulationConfig buildConfigFromInputs() {
        CircuitProfile baseCircuit = (CircuitProfile) cmbCircuit.getSelectedItem();
        if (baseCircuit == null) {
            baseCircuit = circuitCatalog.defaultCircuit();
        }
        long greenMs = PrecisionMillis.secondsToMillisHalfUp(((Number) spnGreenPit.getValue()).doubleValue());
        long vscMs = PrecisionMillis.secondsToMillisHalfUp(((Number) spnVscPit.getValue()).doubleValue());
        long scMs = PrecisionMillis.secondsToMillisHalfUp(((Number) spnScPit.getValue()).doubleValue());
        long serviceMs = PrecisionMillis.secondsToMillisHalfUp(((Number) spnServiceSec.getValue()).doubleValue());

        CircuitProfile configuredCircuit = baseCircuit.withCustomPitLosses(greenMs, vscMs, scMs);

        DriverProfile target = (DriverProfile) cmbTargetDriver.getSelectedItem();
        DriverProfile rival = (DriverProfile) cmbRivalDriver.getSelectedItem();
        int startLap = ((Number) spnStartLap.getValue()).intValue();
        int completedLaps = Math.max(0, startLap - 1);
        TireCompound currentComp = (TireCompound) cmbCurrentCompound.getSelectedItem();
        int tireAge = ((Number) spnTireAge.getValue()).intValue();

        Set<TireCompound> prior = EnumSet.noneOf(TireCompound.class);
        if (chkPriorSoft.isSelected()) {
            prior.add(TireCompound.SOFT);
        }
        if (chkPriorMedium.isSelected()) {
            prior.add(TireCompound.MEDIUM);
        }
        if (chkPriorHard.isSelected()) {
            prior.add(TireCompound.HARD);
        }

        double fuelKg = ((Number) spnFuelKg.getValue()).doubleValue();
        long gapAheadMs = PrecisionMillis.secondsToMillisHalfUp(((Number) spnGapAheadSec.getValue()).doubleValue());
        long rivalGapMs = PrecisionMillis.secondsToMillisHalfUp(((Number) spnRivalGapSec.getValue()).doubleValue());
        FlagStatus flag = (FlagStatus) cmbFlag.getSelectedItem();
        int neutralLaps = ((Number) spnNeutralLaps.getValue()).intValue();

        double speed = switch (cmbSpeed.getSelectedIndex()) {
            case 0 -> 0.5;
            case 2 -> 2.0;
            case 3 -> 4.0;
            default -> 1.0;
        };

        boolean cleanAirRef = cmbMode.getSelectedIndex() == 0;
        double wearOverride = cleanAirRef ? 1.0 : 0.0;
        GridLayoutProfile layout = activePreset != null
                ? activePreset.defaultConfig().gridLayoutProfile()
                : GridLayoutProfile.STANDARD_RACE;
        if (cleanAirRef) {
            layout = GridLayoutProfile.CLEAN_AIR_REFERENCE;
        }

        return new SimulationConfig(
                configuredCircuit,
                activePreset != null ? activePreset.id() : "personalizado",
                activePreset != null ? activePreset.titlePtBr() : "Configuração Personalizada",
                completedLaps,
                target != null ? target.carNumber() : 16,
                rival != null ? rival.carNumber() : 4,
                currentComp != null ? currentComp : TireCompound.MEDIUM,
                tireAge,
                prior,
                fuelKg,
                gapAheadMs,
                rivalGapMs,
                flag != null ? flag : FlagStatus.GREEN,
                neutralLaps,
                serviceMs,
                wearOverride,
                cleanAirRef,
                speed,
                layout
        );
    }

    private void revalidateInputs() {
        SimulationConfig cfg = buildConfigFromInputs();
        CircuitProfile c = cfg.circuit();

        lblCircuitMeta.setText(String.format(PT_BR,
                "%s (%s) • %d voltas • %.3f km/volta • Distância: %.1f km • Abrasiv.: %.2fx",
                c.officialCircuitName(), c.country(), c.totalLaps(),
                c.lapDistanceKm(), c.raceDistanceKm(), c.abrasivenessFactor()));

        long greenEff = c.effectivePitLossMillis(FlagStatus.GREEN, cfg.customServiceMillis());
        long vscEff = c.effectivePitLossMillis(FlagStatus.VSC, cfg.customServiceMillis());
        long scEff = c.effectivePitLossMillis(FlagStatus.SC, cfg.customServiceMillis());
        long vscSave = greenEff - vscEff;
        long scSave = greenEff - scEff;

        txtPitLossSummary.setText(String.format(PT_BR,
                "Verde: %s | VSC est.: %s (econ. %s) | SC est.: %s (econ. %s)",
                PrecisionMillis.formatExactSeconds3(greenEff),
                PrecisionMillis.formatExactSeconds3(vscEff),
                PrecisionMillis.formatExactSeconds3(vscSave),
                PrecisionMillis.formatExactSeconds3(scEff),
                PrecisionMillis.formatExactSeconds3(scSave)));

        txtProvenanceNote.setText(c.greenSourceNote() + " • " + c.neutralizedSourceNote());

        lblRemainingLaps.setText(String.format(PT_BR, "(%d voltas restantes até V%d)",
                cfg.remainingLaps(), c.totalLaps()));

        double projFuel = FuelPhysicsModel.projectFinishFuelKg(
                cfg.targetFuelKg(), cfg.remainingLaps(), c.baseFuelBurnPerLapKg(),
                cfg.initialNeutralizationLaps(), c.createSessionState(cfg.initialFlag(), cfg.customServiceMillis()));
        if (FuelPhysicsModel.isParcFermeReserveEndangered(projFuel)) {
            lblFuelEstimate.setText(String.format(PT_BR, "⚠ Projeção fim: %.2f kg (< 0,800 kg FIA!)", projFuel));
            lblFuelEstimate.setForeground(PitWallTheme.ACCENT_RED);
        } else {
            lblFuelEstimate.setText(String.format(PT_BR, "✓ Projeção fim: %.2f kg (acima de 0,800 kg)", projFuel));
            lblFuelEstimate.setForeground(PitWallTheme.ACCENT_EMERALD);
        }

        List<String> errors = SimulationValidator.validate(cfg);
        if (errors.isEmpty()) {
            lblValidation.setText("✓ Configuração validada — pronta para iniciar o pit-wall.");
            lblValidation.setForeground(PitWallTheme.ACCENT_EMERALD);
            btnStart.setEnabled(true);
        } else {
            lblValidation.setText("<html><body style='width:530px'>⚠ "
                    + String.join("<br>⚠ ", errors) + "</body></html>");
            lblValidation.setForeground(PitWallTheme.ACCENT_RED);
            btnStart.setEnabled(false);
        }
    }

    private void handleLaunchClick() {
        SimulationConfig cfg = buildConfigFromInputs();
        List<String> errors = SimulationValidator.validate(cfg);
        if (!errors.isEmpty()) {
            JOptionPane.showMessageDialog(this, String.join("\n", errors),
                    "Validação da Simulação", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (onLaunchSimulation != null) {
            onLaunchSimulation.accept(cfg);
        }
    }

    private static JTextArea createWrappedDisplayArea(java.awt.Font font, java.awt.Color fg) {
        JTextArea area = new JTextArea();
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setOpaque(false);
        area.setFont(font);
        area.setForeground(fg);
        area.setBorder(null);
        return area;
    }

    private static final class ViewportWidthPanel extends JPanel implements Scrollable {
        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 64;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    private static JCheckBox createDarkCheckBox(String text) {
        JCheckBox cb = new JCheckBox(text);
        cb.setOpaque(false);
        cb.setForeground(PitWallTheme.TEXT_PRIMARY);
        cb.setFont(PitWallTheme.FONT_BODY);
        return cb;
    }

    private static void configureDecimalSpinner(JSpinner spinner, String pattern) {
        spinner.setEditor(new JSpinner.NumberEditor(spinner, pattern));
        PitWallTheme.styleInput(spinner);
    }

    private static final class DarkComboRenderer<T> extends DefaultListCellRenderer {
        private final java.util.function.Function<T, String> formatter;

        DarkComboRenderer(java.util.function.Function<T, String> formatter) {
            this.formatter = formatter;
        }

        @Override
        @SuppressWarnings("unchecked")
        public java.awt.Component getListCellRendererComponent(
                JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
            super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
            setBackground(isSelected ? PitWallTheme.BG_ROW_TARGET : PitWallTheme.BG_INPUT);
            setForeground(PitWallTheme.TEXT_PRIMARY);
            if (value != null) {
                setText(formatter.apply((T) value));
            }
            return this;
        }
    }
}
