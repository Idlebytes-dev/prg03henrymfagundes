package br.com.ifba.simulacao.view;

import br.com.ifba.simulacao.fisica.PrecisionMillis;
import br.com.ifba.simulacao.modelo.RaceSnapshot;
import br.com.ifba.simulacao.modelo.StrategyOption;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.JPanel;

/**
 * Gráfico Java2D de ganho acumulado (segundos) vs "Ficar na pista" com linha zero destacada.
 *
 * <p>Mostra visualmente o custo imediato do pit stop (abaixo da linha zero) e a
 * recuperação volta a volta até o ponto de equilíbrio e o saldo final na bandeira quadriculada.</p>
 */
public final class CumulativeGainChartPanel extends JPanel {

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
    private RaceSnapshot snapshot;

    public CumulativeGainChartPanel() {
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

        // Cabeçalho do gráfico
        g2.setFont(PitWallTheme.FONT_SECTION);
        g2.setColor(PitWallTheme.TEXT_PRIMARY);
        g2.drawString("GANHO ACUMULADO VS FICAR NA PISTA", 12, 20);

        if (snapshot == null || snapshot.finished() || snapshot.remainingLaps() == 0) {
            drawEmptyMessage(g2, w, h, snapshot != null && snapshot.finished()
                    ? "Corrida encerrada — utilize Reiniciar ou Replay para rever a projeção."
                    : "Aguardando cálculo de estratégia...");
            g2.dispose();
            return;
        }

        List<StrategyOption> pitCurves = selectCurvesToPlot(snapshot);
        if (pitCurves.isEmpty()) {
            drawEmptyMessage(g2, w, h, "Sem opções de parada disponíveis para projeção.");
            g2.dispose();
            return;
        }

        int remaining = snapshot.remainingLaps();
        int startLap = snapshot.currentLapNumber();

        // Calcular limites Y incluindo 0.0 sempre
        double minVal = -2.0;
        double maxVal = 2.0;
        for (StrategyOption opt : pitCurves) {
            for (long ms : opt.cumulativeGainByLapMillis()) {
                double sec = ms / 1000.0;
                minVal = Math.min(minVal, sec);
                maxVal = Math.max(maxVal, sec);
            }
        }
        double padY = Math.max(1.5, (maxVal - minVal) * 0.14);
        minVal = Math.floor(minVal - padY);
        maxVal = Math.ceil(maxVal + padY);
        if (maxVal <= minVal) {
            maxVal = minVal + 5.0;
        }

        // Legenda compacta no topo direito
        Color[] palette = {PitWallTheme.ACCENT_CYAN, PitWallTheme.ACCENT_AMBER, PitWallTheme.ACCENT_PURPLE};
        int legendY = 36;
        int legendX = 12;
        g2.setFont(PitWallTheme.FONT_CAPTION);
        for (int idx = 0; idx < pitCurves.size(); idx++) {
            StrategyOption opt = pitCurves.get(idx);
            Color col = idx == 0
                    ? (opt.deltaVsStayOutMillis() >= 0 ? PitWallTheme.ACCENT_EMERALD : PitWallTheme.ACCENT_CYAN)
                    : palette[idx % palette.length];
            String text = opt.labelPtBr() + " (" + PrecisionMillis.formatSignedSeconds3(opt.deltaVsStayOutMillis()) + ")";
            g2.setColor(col);
            g2.fillRoundRect(legendX, legendY - 8, 12, 4, 2, 2);
            g2.setColor(PitWallTheme.TEXT_SECONDARY);
            g2.drawString(text, legendX + 16, legendY - 2);
            legendX += g2.getFontMetrics().stringWidth(text) + 28;
            if (legendX > w - 180) {
                break;
            }
        }

        int left = 54;
        int right = w - 82;
        int top = 46;
        int bottom = h - 30;
        int plotW = Math.max(40, right - left);
        int plotH = Math.max(40, bottom - top);

        // Fundo da área de plotagem
        g2.setColor(PitWallTheme.BG_INPUT);
        g2.fillRoundRect(left, top, plotW, plotH, 6, 6);

        // Grade horizontal + rótulos Y
        g2.setFont(PitWallTheme.FONT_MONO_SM);
        int yTicks = 4;
        for (int t = 0; t <= yTicks; t++) {
            double val = minVal + ((maxVal - minVal) * t / yTicks);
            int py = mapY(val, minVal, maxVal, top, plotH);
            g2.setColor(new Color(0x21, 0x2C, 0x40));
            g2.setStroke(new BasicStroke(1f));
            g2.drawLine(left, py, right, py);
            String label = String.format(PT_BR, "%+.0fs", val);
            FontMetrics fm = g2.getFontMetrics();
            g2.setColor(PitWallTheme.TEXT_MUTED);
            g2.drawString(label, left - fm.stringWidth(label) - 6, py + 4);
        }

        // Linha ZERO (equilíbrio = 0,0 s)
        int zeroY = mapY(0.0, minVal, maxVal, top, plotH);
        g2.setColor(new Color(0xE2, 0xE8, 0xF0, 180));
        g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{6f, 4f}, 0f));
        g2.drawLine(left, zeroY, right, zeroY);
        g2.setFont(PitWallTheme.FONT_BADGE);
        g2.setColor(PitWallTheme.TEXT_SECONDARY);
        g2.drawString("0,0 s", left + 6, Math.max(top + 13, zeroY - 4));

        // Eixo X (voltas)
        int xStep = Math.max(1, remaining / 5);
        int lastPx = mapX(remaining - 1, remaining, left, plotW);
        g2.setFont(PitWallTheme.FONT_MONO_SM);
        for (int i = 0; i < remaining - 1; i += xStep) {
            int px = mapX(i, remaining, left, plotW);
            g2.setColor(new Color(0x1D, 0x26, 0x38));
            g2.setStroke(new BasicStroke(1f));
            g2.drawLine(px, top, px, bottom);
            if (lastPx - px >= 30) {
                String lapLbl = "V" + (startLap + i);
                g2.setColor(PitWallTheme.TEXT_MUTED);
                g2.drawString(lapLbl, px - 9, bottom + 15);
            }
        }
        // Sempre mostrar última volta
        g2.setColor(PitWallTheme.TEXT_SECONDARY);
        g2.drawString("V" + snapshot.totalLaps(), lastPx - 10, bottom + 15);

        // Plotar curvas secundárias primeiro e principal por cima
        for (int idx = pitCurves.size() - 1; idx >= 0; idx--) {
            StrategyOption opt = pitCurves.get(idx);
            long[] series = opt.cumulativeGainByLapMillis();
            if (series.length == 0) {
                continue;
            }
            boolean primary = (idx == 0);
            Color lineCol = primary
                    ? (opt.deltaVsStayOutMillis() >= 0 ? PitWallTheme.ACCENT_EMERALD : PitWallTheme.ACCENT_CYAN)
                    : palette[idx % palette.length];

            if (primary && series.length > 1) {
                fillAreaRelativeToZero(g2, series, minVal, maxVal, left, top, plotW, plotH, zeroY);
            }

            Path2D path = new Path2D.Double();
            for (int i = 0; i < series.length; i++) {
                double px = mapX(i, remaining, left, plotW);
                double py = mapY(series[i] / 1000.0, minVal, maxVal, top, plotH);
                if (i == 0) {
                    path.moveTo(px, py);
                } else {
                    path.lineTo(px, py);
                }
            }

            g2.setColor(lineCol);
            if (primary) {
                g2.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            } else {
                g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                        10f, new float[]{5f, 4f}, 0f));
            }
            g2.draw(path);

            // Ponto final + pill de saldo
            int endX = mapX(series.length - 1, remaining, left, plotW);
            int endY = mapY(series[series.length - 1] / 1000.0, minVal, maxVal, top, plotH);
            g2.fillOval(endX - 4, endY - 4, 8, 8);

            if (primary) {
                String badge = PrecisionMillis.formatSignedSeconds3(opt.deltaVsStayOutMillis());
                g2.setFont(PitWallTheme.FONT_MONO_MD);
                FontMetrics fm = g2.getFontMetrics();
                int bw = fm.stringWidth(badge) + 12;
                int bh = 20;
                int bx = right + 6;
                int by = Math.max(top + 2, Math.min(bottom - bh - 2, endY - bh / 2));
                Color pillBg = opt.deltaVsStayOutMillis() >= 0
                        ? PitWallTheme.ACCENT_GREEN_DARK
                        : PitWallTheme.ACCENT_RED_DARK;
                Color pillFg = opt.deltaVsStayOutMillis() >= 0
                        ? PitWallTheme.ACCENT_EMERALD
                        : PitWallTheme.ACCENT_RED;
                g2.setColor(pillBg);
                g2.fillRoundRect(bx, by, bw, bh, 6, 6);
                g2.setColor(pillFg);
                g2.setStroke(new BasicStroke(1f));
                g2.drawRoundRect(bx, by, bw, bh, 6, 6);
                g2.drawString(badge, bx + 6, by + 14);
            }
        }

        // Borda da área de plotagem
        g2.setColor(PitWallTheme.BORDER_SUBTLE);
        g2.setStroke(new BasicStroke(1f));
        g2.drawRoundRect(left, top, plotW, plotH, 6, 6);
        g2.dispose();
    }

    private void fillAreaRelativeToZero(
            Graphics2D g2, long[] series, double minVal, double maxVal,
            int left, int top, int plotW, int plotH, int zeroY) {
        int n = series.length;
        for (int i = 0; i < n - 1; i++) {
            double x1 = mapX(i, n, left, plotW);
            double x2 = mapX(i + 1, n, left, plotW);
            double v1 = series[i] / 1000.0;
            double v2 = series[i + 1] / 1000.0;
            double y1 = mapY(v1, minVal, maxVal, top, plotH);
            double y2 = mapY(v2, minVal, maxVal, top, plotH);

            boolean avgPos = (v1 + v2) >= 0.0;
            g2.setColor(avgPos
                    ? new Color(0x10, 0xB9, 0x81, 42)
                    : new Color(0xEF, 0x44, 0x44, 34));
            Path2D quad = new Path2D.Double();
            quad.moveTo(x1, zeroY);
            quad.lineTo(x1, y1);
            quad.lineTo(x2, y2);
            quad.lineTo(x2, zeroY);
            quad.closePath();
            g2.fill(quad);
        }
    }

    private List<StrategyOption> selectCurvesToPlot(RaceSnapshot snap) {
        List<StrategyOption> selected = new ArrayList<>(3);
        StrategyOption best = snap.recommendation().bestOption();
        if (best != null && !best.stayOut() && best.cumulativeGainByLapMillis().length > 0) {
            selected.add(best);
        }
        for (StrategyOption opt : snap.recommendation().allOptions()) {
            if (!opt.stayOut() && opt.legal() && opt.cumulativeGainByLapMillis().length > 0) {
                boolean already = selected.stream().anyMatch(s -> s.id().equals(opt.id()));
                if (!already) {
                    selected.add(opt);
                }
            }
            if (selected.size() >= 3) {
                break;
            }
        }
        return selected;
    }

    private int mapX(int index, int count, int left, int plotW) {
        if (count <= 1) {
            return left + plotW / 2;
        }
        return left + (int) Math.round((index / (double) (count - 1)) * plotW);
    }

    private int mapY(double val, double minVal, double maxVal, int top, int plotH) {
        double ratio = (val - minVal) / (maxVal - minVal);
        return top + plotH - (int) Math.round(ratio * plotH);
    }

    private void drawEmptyMessage(Graphics2D g2, int w, int h, String message) {
        g2.setFont(PitWallTheme.FONT_BODY);
        g2.setColor(PitWallTheme.TEXT_MUTED);
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(message, Math.max(12, (w - fm.stringWidth(message)) / 2), h / 2);
    }
}
