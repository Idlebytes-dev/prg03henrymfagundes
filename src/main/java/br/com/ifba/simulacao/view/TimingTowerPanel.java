package br.com.ifba.simulacao.view;

import br.com.ifba.simulacao.fisica.PrecisionMillis;
import br.com.ifba.simulacao.modelo.CarStateSnapshot;
import br.com.ifba.simulacao.modelo.RaceSnapshot;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;

/**
 * Torre de tempos estilo Fórmula 1 com 20 carros, barras de cor da equipe,
 * ícones de composto, colunas tabulares alinhadas e seleção de Alvo/Rival.
 */
public final class TimingTowerPanel extends JPanel {

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");

    private final TimingTableModel tableModel = new TimingTableModel();
    private final JTable table = new JTable(tableModel);
    private final JLabel selectionSummary = PitWallTheme.createLabel(
            "Selecione um carro na torre para definir como Alvo ou Rival.",
            PitWallTheme.FONT_CAPTION, PitWallTheme.TEXT_SECONDARY);
    private final JButton btnSetTarget = PitWallTheme.createPrimaryButton("Definir Alvo");
    private final JButton btnSetRival = PitWallTheme.createSecondaryButton("Definir Rival");

    private final IntConsumer onSelectTarget;
    private final IntConsumer onSelectRival;
    private int currentTargetCar;
    private int currentRivalCar;

    public TimingTowerPanel(IntConsumer onSelectTarget, IntConsumer onSelectRival) {
        this.onSelectTarget = onSelectTarget;
        this.onSelectRival = onSelectRival;

        setLayout(new BorderLayout(0, 6));
        setBackground(PitWallTheme.BG_PANEL);
        setBorder(PitWallTheme.cardBorder());

        // Cabeçalho da torre
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.add(PitWallTheme.createLabel("TORRE DE TEMPOS • 20 CARROS",
                PitWallTheme.FONT_SECTION, PitWallTheme.TEXT_PRIMARY), BorderLayout.WEST);
        header.add(PitWallTheme.createLabel("ALVO (azul) • RIVAL (âmbar)",
                PitWallTheme.FONT_CAPTION, PitWallTheme.TEXT_MUTED), BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        // Tabela estilizada
        table.setBackground(PitWallTheme.BG_ROW_EVEN);
        table.setForeground(PitWallTheme.TEXT_PRIMARY);
        table.setGridColor(new Color(0x1E, 0x29, 0x3B));
        table.setRowHeight(25);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFillsViewportHeight(true);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);
        table.getAccessibleContext().setAccessibleName("Torre de tempos dos 20 carros");

        JTableHeader th = table.getTableHeader();
        th.setBackground(PitWallTheme.BG_HEADER);
        th.setForeground(PitWallTheme.TEXT_SECONDARY);
        th.setFont(PitWallTheme.FONT_BADGE);
        th.setReorderingAllowed(false);
        th.setPreferredSize(new Dimension(th.getPreferredSize().width, 26));
        th.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, PitWallTheme.BORDER_SUBTLE));

        configureColumns();

        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateActionButtons();
            }
        });

        JScrollPane scroll = new JScrollPane(table);
        PitWallTheme.styleScrollPane(scroll);
        add(scroll, BorderLayout.CENTER);

        // Rodapé de ações de seleção
        JPanel footer = new JPanel(new BorderLayout(8, 0));
        footer.setOpaque(false);
        footer.add(selectionSummary, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        actions.setOpaque(false);
        btnSetTarget.setEnabled(false);
        btnSetRival.setEnabled(false);
        btnSetTarget.addActionListener(e -> {
            CarStateSnapshot selected = getSelectedCar();
            if (selected != null && this.onSelectTarget != null) {
                this.onSelectTarget.accept(selected.carNumber());
            }
        });
        btnSetRival.addActionListener(e -> {
            CarStateSnapshot selected = getSelectedCar();
            if (selected != null && this.onSelectRival != null) {
                this.onSelectRival.accept(selected.carNumber());
            }
        });
        actions.add(btnSetTarget);
        actions.add(btnSetRival);
        footer.add(actions, BorderLayout.EAST);
        add(footer, BorderLayout.SOUTH);
    }

    private void configureColumns() {
        int[] widths = {38, 66, 58, 62, 58, 28, 72, 42, 66};
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
            table.getColumnModel().getColumn(i).setCellRenderer(new TowerCellRenderer());
        }
        table.getColumnModel().getColumn(0).setMinWidth(34);
        table.getColumnModel().getColumn(0).setMaxWidth(44);
        table.getColumnModel().getColumn(5).setMinWidth(24);
        table.getColumnModel().getColumn(5).setMaxWidth(34);
    }

    public void updateSnapshot(RaceSnapshot snapshot) {
        if (snapshot == null) {
            return;
        }
        CarStateSnapshot previouslySelected = getSelectedCar();
        int prevSelectedNumber = previouslySelected != null ? previouslySelected.carNumber() : -1;

        this.currentTargetCar = snapshot.targetCarNumber();
        this.currentRivalCar = snapshot.rivalCarNumber();
        tableModel.setCars(snapshot.cars());

        if (prevSelectedNumber >= 0) {
            for (int i = 0; i < snapshot.cars().size(); i++) {
                if (snapshot.cars().get(i).carNumber() == prevSelectedNumber) {
                    table.setRowSelectionInterval(i, i);
                    break;
                }
            }
        }
        updateActionButtons();
    }

    private CarStateSnapshot getSelectedCar() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= tableModel.cars.size()) {
            return null;
        }
        return tableModel.cars.get(row);
    }

    private void updateActionButtons() {
        CarStateSnapshot sel = getSelectedCar();
        if (sel == null) {
            btnSetTarget.setEnabled(false);
            btnSetRival.setEnabled(false);
            selectionSummary.setText("Clique em um carro para trocar Alvo ou Rival.");
            return;
        }
        btnSetTarget.setEnabled(sel.carNumber() != currentTargetCar);
        btnSetRival.setEnabled(sel.carNumber() != currentRivalCar && sel.carNumber() != currentTargetCar);
        selectionSummary.setText(String.format(PT_BR,
                "P%d #%d %s (%s) • %s %dv • %.1f kg",
                sel.position(), sel.carNumber(), sel.driverCode(), sel.teamName(),
                sel.currentCompound().getNomePtBr(), sel.tireAgeLaps(), sel.fuelRemainingKg()));
    }

    private static final class TimingTableModel extends AbstractTableModel {
        private static final String[] COLUMNS = {
                "POS", "PIL", "INT", "LÍDER", "PNEU", "PAR", "ÚLT. VOLTA", "COMB", "STATUS"
        };
        private List<CarStateSnapshot> cars = List.of();

        void setCars(List<CarStateSnapshot> newCars) {
            this.cars = newCars;
            fireTableDataChanged();
        }

        @Override
        public int getRowCount() {
            return cars.size();
        }

        @Override
        public int getColumnCount() {
            return COLUMNS.length;
        }

        @Override
        public String getColumnName(int column) {
            return COLUMNS[column];
        }

        @Override
        public Object getValueAt(int rowIndex, int columnIndex) {
            CarStateSnapshot c = cars.get(rowIndex);
            return switch (columnIndex) {
                case 0 -> "P" + c.position();
                case 1 -> c.driverCode();
                case 2 -> c.position() == 1 ? "LÍDER" : formatTowerGap(c.intervalAheadMillis());
                case 3 -> c.position() == 1 ? "—" : formatTowerGap(c.gapToLeaderMillis());
                case 4 -> c.tireAgeLaps() + "v";
                case 5 -> String.valueOf(c.pitStopsCompleted());
                case 6 -> PrecisionMillis.formatLapTime(c.lastLapTimeMillis());
                case 7 -> String.format(PT_BR, "%.1f", c.fuelRemainingKg());
                case 8 -> buildStatusText(c);
                default -> "";
            };
        }

        private String formatTowerGap(long gapMillis) {
            if (gapMillis <= 0L) {
                return "LÍDER";
            }
            return String.format(PT_BR, "+%.2f", gapMillis / 1000.0);
        }

        private String buildStatusText(CarStateSnapshot c) {
            if (c.hasQueuedPitStop()) {
                return "BOX → " + c.queuedPitCompound().getCodigoCurto();
            }
            if (c.atTireCliff()) {
                return "CLIFF!";
            }
            if (c.fuelReserveWarning()) {
                return "COMB!";
            }
            if (c.drsActive()) {
                return "DRS";
            }
            if (c.inDirtyAir()) {
                return "AR SUJO";
            }
            return c.hasFulfilledDryCompoundRule() ? "OK" : "1 COMP";
        }
    }

    private final class TowerCellRenderer extends DefaultTableCellRenderer {
        private Color stripeColor;

        @Override
        public Component getTableCellRendererComponent(
                JTable tbl, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(tbl, value, isSelected, hasFocus, row, column);
            CarStateSnapshot car = tableModel.cars.get(row);
            boolean isTarget = car.carNumber() == currentTargetCar;
            boolean isRival = car.carNumber() == currentRivalCar;

            stripeColor = (column == 1)
                    ? PitWallTheme.parseHexColor(car.teamColorHex(), PitWallTheme.ACCENT_CYAN)
                    : null;

            Color bg;
            if (isSelected) {
                bg = new Color(0x22, 0x3B, 0x5A);
            } else if (isTarget) {
                bg = PitWallTheme.BG_ROW_TARGET;
            } else if (isRival) {
                bg = PitWallTheme.BG_ROW_RIVAL;
            } else {
                bg = (row % 2 == 0) ? PitWallTheme.BG_ROW_EVEN : PitWallTheme.BG_ROW_ODD;
            }
            setBackground(bg);
            setIcon(null);
            setBorder(BorderFactory.createEmptyBorder(0, column == 1 ? 9 : 3, 0, 3));

            switch (column) {
                case 0 -> {
                    setHorizontalAlignment(SwingConstants.CENTER);
                    setFont(PitWallTheme.FONT_MONO_MD);
                    setForeground(car.position() <= 3 ? PitWallTheme.ACCENT_AMBER : PitWallTheme.TEXT_PRIMARY);
                }
                case 1 -> {
                    setHorizontalAlignment(SwingConstants.LEFT);
                    setFont(PitWallTheme.FONT_BODY_BOLD);
                    String suffix = isTarget ? " ★" : (isRival ? " ◆" : "");
                    setText(car.driverCode() + suffix);
                    setForeground(isTarget ? PitWallTheme.ACCENT_CYAN
                            : (isRival ? PitWallTheme.ACCENT_ORANGE : PitWallTheme.TEXT_PRIMARY));
                }
                case 2, 3, 6, 7 -> {
                    setHorizontalAlignment(SwingConstants.RIGHT);
                    setFont(PitWallTheme.FONT_MONO_SM);
                    setForeground(column == 2 && car.position() == 1
                            ? PitWallTheme.ACCENT_EMERALD
                            : PitWallTheme.TEXT_SECONDARY);
                }
                case 4 -> {
                    setHorizontalAlignment(SwingConstants.LEFT);
                    setFont(PitWallTheme.FONT_MONO_MD);
                    setIcon(new CompoundIcon(car.currentCompound(), 16));
                    setIconTextGap(5);
                    setForeground(car.atTireCliff() ? PitWallTheme.ACCENT_RED : PitWallTheme.TEXT_PRIMARY);
                }
                case 5 -> {
                    setHorizontalAlignment(SwingConstants.CENTER);
                    setFont(PitWallTheme.FONT_MONO_SM);
                    setForeground(PitWallTheme.TEXT_SECONDARY);
                }
                case 8 -> {
                    setHorizontalAlignment(SwingConstants.CENTER);
                    setFont(PitWallTheme.FONT_BADGE);
                    String st = String.valueOf(value);
                    if (st.startsWith("BOX")) {
                        setForeground(PitWallTheme.ACCENT_CYAN);
                    } else if (st.equals("CLIFF!") || st.equals("COMB!")) {
                        setForeground(PitWallTheme.ACCENT_RED);
                    } else if (st.equals("DRS")) {
                        setForeground(PitWallTheme.ACCENT_EMERALD);
                    } else if (st.equals("AR SUJO") || st.equals("1 COMP")) {
                        setForeground(PitWallTheme.ACCENT_AMBER);
                    } else {
                        setForeground(PitWallTheme.TEXT_MUTED);
                    }
                }
                default -> {
                    setHorizontalAlignment(SwingConstants.LEFT);
                    setFont(PitWallTheme.FONT_BODY);
                    setForeground(PitWallTheme.TEXT_PRIMARY);
                }
            }
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (stripeColor != null) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(stripeColor);
                g2.fillRoundRect(3, 4, 4, getHeight() - 8, 2, 2);
                g2.dispose();
            }
        }
    }
}
