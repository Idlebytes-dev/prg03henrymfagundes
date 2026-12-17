package br.com.ifba.simulacao.view;

import br.com.ifba.simulacao.modelo.CarStateSnapshot;
import br.com.ifba.simulacao.modelo.RaceSnapshot;
import br.com.ifba.simulacao.pneu.TireCompound;
import br.com.ifba.simulacao.pneu.TireDegradationStrategy;
import br.com.ifba.simulacao.pneu.TireStrategyFactory;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.util.Locale;
import javax.swing.JPanel;

/**
 * Curva não-linear de degradação de pneus e limiares de cliff (SRS BR-STR-03).
 *
 * <p>Plota Macio, Médio e Duro com seus respectivos limiares de cliff (18v, 28v, 42v)
 * e destaca a posição atual do piloto alvo e do rival sobre suas curvas.</p>
 */
public final class TireDegradationChartPanel extends JPanel {

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
    private static final int MAX_AGE_AXIS = 44;
    private static final double MAX_LOSS_AXIS = 4.2;

    private RaceSnapshot snapshot;

    public TireDegradationChartPanel() {
        setBackground(PitWallTheme.BG_PANEL);
        setOpaque(true);
        setPreferredSize(new Dimension(420, 215));
        setMinimumSize(new Dimension(280, 165));
    }

    public void updateSnapshot(RaceSnapshot snapshot) {
        this.snapshot = snapshot;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

        int w = getWidth();
        int h = getHeight();
        double wearFactor = snapshot != null ? snapshot.activeWearMultiplier() : 1.0;

        g2.setFont(PitWallTheme.FONT_SECTION);
        g2.setColor(PitWallTheme.TEXT_PRIMARY);
        g2.drawString(String.format(PT_BR, "CURVA DE DESGASTE & CLIFF (BR-STR-03 • Fator %.2fx)", wearFactor), 12, 20);

        // Legenda de compostos e cliffs
        int lx = 12;
        int ly = 36;
        g2.setFont(PitWallTheme.FONT_CAPTION);
        for (TireCompound c : TireCompound.values()) {
            TireDegradationStrategy strat = TireStrategyFactory.forCompound(c);
            Color col = PitWallTheme.compoundColor(c);
            String text = c.getNomePtBr() + " (cliff " + strat.getCliffLap() + "v)";
            g2.setColor(col);
            g2.fillRoundRect(lx, ly - 8, 12, 4, 2, 2);
            g2.setColor(PitWallTheme.TEXT_SECONDARY);
            g2.drawString(text, lx + 16, ly - 2);
            lx += g2.getFontMetrics().stringWidth(text) + 26;
        }

        int left = 50;
        int right = w - 18;
        int top = 46;
        int bottom = h - 30;
        int plotW = Math.max(40, right - left);
        int plotH = Math.max(40, bottom - top);

        g2.setColor(PitWallTheme.BG_INPUT);
        g2.fillRoundRect(left, top, plotW, plotH, 6, 6);

        // Grade Y (perda s/volta)
        g2.setFont(PitWallTheme.FONT_MONO_SM);
        for (int t = 0; t <= 4; t++) {
            double val = (MAX_LOSS_AXIS * t) / 4.0;
            int py = mapY(val, top, plotH);
            g2.setColor(new Color(0x21, 0x2C, 0x40));
            g2.setStroke(new BasicStroke(1f));
            g2.drawLine(left, py, right, py);
            String lbl = String.format(PT_BR, "+%.1fs", val);
            FontMetrics fm = g2.getFontMetrics();
            g2.setColor(PitWallTheme.TEXT_MUTED);
            g2.drawString(lbl, left - fm.stringWidth(lbl) - 6, py + 4);
        }

        // Grade X (idade em voltas)
        for (int age = 0; age <= MAX_AGE_AXIS; age += 5) {
            int px = mapX(age, left, plotW);
            g2.setColor(new Color(0x1D, 0x26, 0x38));
            g2.drawLine(px, top, px, bottom);
            g2.setColor(PitWallTheme.TEXT_MUTED);
            g2.drawString(age + "v", px - 7, bottom + 15);
        }

        // Linhas verticais de cliff para cada composto
        for (TireCompound c : TireCompound.values()) {
            TireDegradationStrategy strat = TireStrategyFactory.forCompound(c);
            int cliffPx = mapX(strat.getCliffLap(), left, plotW);
            Color col = PitWallTheme.compoundColor(c);
            g2.setColor(new Color(col.getRed(), col.getGreen(), col.getBlue(), 85));
            g2.setStroke(new BasicStroke(1.1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                    10f, new float[]{4f, 4f}, 0f));
            g2.drawLine(cliffPx, top, cliffPx, bottom);
        }

        // Plotar curvas de degradação dos 3 compostos
        for (TireCompound c : TireCompound.values()) {
            TireDegradationStrategy strat = TireStrategyFactory.forCompound(c);
            Color col = PitWallTheme.compoundColor(c);
            Path2D path = new Path2D.Double();
            boolean started = false;
            for (int age = 0; age <= MAX_AGE_AXIS; age++) {
                double deg = strat.calculateLapDegradationSeconds(age, wearFactor);
                if (deg > MAX_LOSS_AXIS + 0.6) {
                    break;
                }
                double clamped = Math.min(MAX_LOSS_AXIS, deg);
                double px = mapX(age, left, plotW);
                double py = mapY(clamped, top, plotH);
                if (!started) {
                    path.moveTo(px, py);
                    started = true;
                } else {
                    path.lineTo(px, py);
                }
            }
            g2.setColor(col);
            g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(path);
        }

        // Destacar posição atual do Piloto Alvo e do Rival
        if (snapshot != null) {
            drawCarMarker(g2, snapshot.rivalCar(), wearFactor, left, top, plotW, plotH, false);
            drawCarMarker(g2, snapshot.targetCar(), wearFactor, left, top, plotW, plotH, true);
        }

        g2.setColor(PitWallTheme.BORDER_SUBTLE);
        g2.setStroke(new BasicStroke(1f));
        g2.drawRoundRect(left, top, plotW, plotH, 6, 6);
        g2.dispose();
    }

    private void drawCarMarker(
            Graphics2D g2, CarStateSnapshot car, double wearFactor,
            int left, int top, int plotW, int plotH, boolean isTarget) {
        if (car == null) {
            return;
        }
        TireDegradationStrategy strat = TireStrategyFactory.forCompound(car.currentCompound());
        int age = Math.min(MAX_AGE_AXIS, car.tireAgeLaps());
        double deg = Math.min(MAX_LOSS_AXIS, strat.calculateLapDegradationSeconds(car.tireAgeLaps(), wearFactor));
        int px = mapX(age, left, plotW);
        int py = mapY(deg, top, plotH);

        Color ring = isTarget ? PitWallTheme.ACCENT_CYAN : PitWallTheme.ACCENT_ORANGE;
        g2.setColor(new Color(ring.getRed(), ring.getGreen(), ring.getBlue(), 65));
        g2.fillOval(px - 9, py - 9, 18, 18);
        g2.setColor(ring);
        g2.fillOval(px - 5, py - 5, 10, 10);
        g2.setColor(Color.WHITE);
        g2.setStroke(new BasicStroke(1.3f));
        g2.drawOval(px - 5, py - 5, 10, 10);

        String tag = (isTarget ? "ALVO " : "RIVAL ") + car.driverCode()
                + " • " + car.currentCompound().getCodigoCurto() + " " + car.tireAgeLaps() + "v";
        g2.setFont(PitWallTheme.FONT_BADGE);
        FontMetrics fm = g2.getFontMetrics();
        int tw = fm.stringWidth(tag) + 10;
        int th = 18;
        int tx = Math.min(left + plotW - tw - 4, Math.max(left + 4, px + (isTarget ? 10 : -tw - 10)));
        int ty = Math.max(top + 4, Math.min(top + plotH - th - 4, py + (isTarget ? -24 : 8)));

        g2.setColor(PitWallTheme.BG_HEADER);
        g2.fillRoundRect(tx, ty, tw, th, 5, 5);
        g2.setColor(ring);
        g2.setStroke(new BasicStroke(1f));
        g2.drawRoundRect(tx, ty, tw, th, 5, 5);
        g2.setColor(PitWallTheme.TEXT_PRIMARY);
        g2.drawString(tag, tx + 5, ty + 13);
    }

    private int mapX(int age, int left, int plotW) {
        return left + (int) Math.round((age / (double) MAX_AGE_AXIS) * plotW);
    }

    private int mapY(double lossSec, int top, int plotH) {
        double ratio = Math.max(0.0, Math.min(1.0, lossSec / MAX_LOSS_AXIS));
        return top + plotH - (int) Math.round(ratio * plotH);
    }
}
