package br.com.ifba.simulacao.view;

import br.com.ifba.simulacao.pneu.TireCompound;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.Icon;

/**
 * Ícone vetorial estilo F1 com anel lateral colorido do composto (S/M/H).
 */
public final class CompoundIcon implements Icon {

    private final TireCompound compound;
    private final int size;

    public CompoundIcon(TireCompound compound, int size) {
        this.compound = compound;
        this.size = size;
    }

    @Override
    public void paintIcon(Component c, Graphics g, int x, int y) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        Color ring = PitWallTheme.compoundColor(compound);
        int pad = 1;
        int d = size - (pad * 2);

        // Fundo escuro do pneu
        g2.setColor(new Color(0x0B, 0x0F, 0x17));
        g2.fillOval(x + pad, y + pad, d, d);

        // Anel lateral colorido
        g2.setColor(ring);
        g2.setStroke(new BasicStroke(Math.max(2f, size * 0.14f)));
        g2.drawOval(x + pad + 1, y + pad + 1, d - 2, d - 2);

        // Letra central
        String letter = compound != null ? compound.getCodigoCurto() : "?";
        g2.setFont(PitWallTheme.FONT_BADGE.deriveFont(Font.BOLD, Math.max(9f, size * 0.52f)));
        FontMetrics fm = g2.getFontMetrics();
        int tx = x + (size - fm.stringWidth(letter)) / 2;
        int ty = y + ((size - fm.getHeight()) / 2) + fm.getAscent();
        g2.setColor(ring);
        g2.drawString(letter, tx, ty);

        g2.dispose();
    }

    @Override
    public int getIconWidth() {
        return size;
    }

    @Override
    public int getIconHeight() {
        return size;
    }
}
