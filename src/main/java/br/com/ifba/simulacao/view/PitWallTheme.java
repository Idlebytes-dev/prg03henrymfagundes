package br.com.ifba.simulacao.view;

import br.com.ifba.sessao.estado.FlagStatus;
import br.com.ifba.simulacao.pneu.TireCompound;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.border.Border;

/**
 * Paleta escura, tipografia tabular e componentes padronizados inspirados
 * em softwares profissionais de engenharia de corrida e pit-wall de Fórmula 1.
 */
public final class PitWallTheme {

    public static final Color BG_CANVAS = new Color(0x0B, 0x0F, 0x17);
    public static final Color BG_HEADER = new Color(0x0E, 0x14, 0x1F);
    public static final Color BG_PANEL = new Color(0x12, 0x19, 0x26);
    public static final Color BG_CARD = new Color(0x18, 0x22, 0x33);
    public static final Color BG_CARD_ELEVATED = new Color(0x1E, 0x2A, 0x3E);
    public static final Color BG_INPUT = new Color(0x0F, 0x16, 0x22);
    public static final Color BG_ROW_EVEN = new Color(0x13, 0x1A, 0x27);
    public static final Color BG_ROW_ODD = new Color(0x16, 0x1F, 0x2E);
    public static final Color BG_ROW_TARGET = new Color(0x16, 0x32, 0x4A);
    public static final Color BG_ROW_RIVAL = new Color(0x2F, 0x22, 0x1A);

    public static final Color BORDER_SUBTLE = new Color(0x27, 0x34, 0x4A);
    public static final Color BORDER_STRONG = new Color(0x3B, 0x4F, 0x70);

    public static final Color TEXT_PRIMARY = new Color(0xF1, 0xF5, 0xF9);
    public static final Color TEXT_SECONDARY = new Color(0x94, 0xA3, 0xB8);
    public static final Color TEXT_MUTED = new Color(0x64, 0x74, 0x8B);

    public static final Color ACCENT_CYAN = new Color(0x38, 0xBD, 0xF8);
    public static final Color ACCENT_EMERALD = new Color(0x10, 0xB9, 0x81);
    public static final Color ACCENT_GREEN_DARK = new Color(0x0D, 0x3B, 0x2E);
    public static final Color ACCENT_AMBER = new Color(0xF5, 0x9E, 0x0B);
    public static final Color ACCENT_AMBER_DARK = new Color(0x3E, 0x2B, 0x0B);
    public static final Color ACCENT_ORANGE = new Color(0xF9, 0x73, 0x16);
    public static final Color ACCENT_RED = new Color(0xEF, 0x44, 0x44);
    public static final Color ACCENT_RED_DARK = new Color(0x45, 0x15, 0x1A);
    public static final Color ACCENT_PURPLE = new Color(0xA7, 0x8B, 0xFA);

    public static final Color TIRE_SOFT = new Color(0xEF, 0x44, 0x44);
    public static final Color TIRE_MEDIUM = new Color(0xEA, 0xB3, 0x08);
    public static final Color TIRE_HARD = new Color(0xE2, 0xE8, 0xF0);

    private static final String SANS_FAMILY = pickFont("Inter", "Segoe UI", "Ubuntu", "DejaVu Sans", Font.SANS_SERIF);
    private static final String MONO_FAMILY = pickFont("JetBrains Mono", "DejaVu Sans Mono", "Ubuntu Mono", "Consolas", Font.MONOSPACED);

    public static final Font FONT_HERO = new Font(SANS_FAMILY, Font.BOLD, 20);
    public static final Font FONT_TITLE = new Font(SANS_FAMILY, Font.BOLD, 16);
    public static final Font FONT_SECTION = new Font(SANS_FAMILY, Font.BOLD, 13);
    public static final Font FONT_BODY = new Font(SANS_FAMILY, Font.PLAIN, 12);
    public static final Font FONT_BODY_BOLD = new Font(SANS_FAMILY, Font.BOLD, 12);
    public static final Font FONT_CAPTION = new Font(SANS_FAMILY, Font.PLAIN, 11);
    public static final Font FONT_BADGE = new Font(SANS_FAMILY, Font.BOLD, 11);

    public static final Font FONT_MONO_HERO = new Font(MONO_FAMILY, Font.BOLD, 22);
    public static final Font FONT_MONO_LG = new Font(MONO_FAMILY, Font.BOLD, 15);
    public static final Font FONT_MONO_MD = new Font(MONO_FAMILY, Font.BOLD, 12);
    public static final Font FONT_MONO_SM = new Font(MONO_FAMILY, Font.PLAIN, 11);

    private PitWallTheme() {
    }

    private static String pickFont(String... candidates) {
        try {
            Set<String> available = Arrays.stream(
                    GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames())
                    .collect(Collectors.toSet());
            for (String candidate : candidates) {
                if (available.contains(candidate)) {
                    return candidate;
                }
            }
        } catch (RuntimeException ignored) {
            // Ambiente headless sem enumeração completa de fontes
        }
        return candidates[candidates.length - 1];
    }

    public static Color compoundColor(TireCompound compound) {
        if (compound == null) {
            return TEXT_SECONDARY;
        }
        return switch (compound) {
            case SOFT -> TIRE_SOFT;
            case MEDIUM -> TIRE_MEDIUM;
            case HARD -> TIRE_HARD;
        };
    }

    public static Color flagAccentColor(FlagStatus status) {
        if (status == null) {
            return ACCENT_EMERALD;
        }
        return switch (status) {
            case GREEN -> ACCENT_EMERALD;
            case VSC -> ACCENT_AMBER;
            case SC -> ACCENT_ORANGE;
            case RED -> ACCENT_RED;
        };
    }

    public static Color flagSurfaceColor(FlagStatus status) {
        if (status == null) {
            return ACCENT_GREEN_DARK;
        }
        return switch (status) {
            case GREEN -> ACCENT_GREEN_DARK;
            case VSC -> ACCENT_AMBER_DARK;
            case SC -> new Color(0x45, 0x24, 0x0B);
            case RED -> ACCENT_RED_DARK;
        };
    }

    public static Color parseHexColor(String hex, Color fallback) {
        if (hex == null || hex.isBlank()) {
            return fallback;
        }
        try {
            return Color.decode(hex.trim());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    public static Border cardBorder() {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_SUBTLE, 1),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)
        );
    }

    public static Border accentCardBorder(Color accent) {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(accent, 1),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)
        );
    }

    public static JPanel createPanel(Color bg) {
        JPanel panel = new JPanel();
        panel.setBackground(bg);
        panel.setOpaque(true);
        return panel;
    }

    public static JLabel createLabel(String text, Font font, Color fg) {
        JLabel label = new JLabel(text);
        label.setFont(font);
        label.setForeground(fg);
        return label;
    }

    public static JButton createButton(String text, Color bg, Color fg, Color borderColor) {
        JButton button = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color fill = getBackground();
                if (!isEnabled()) {
                    fill = new Color(0x1B, 0x23, 0x33);
                } else if (getModel().isPressed()) {
                    fill = fill.darker();
                } else if (getModel().isRollover()) {
                    fill = brighten(fill, 18);
                }
                g2.setColor(fill);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
                g2.setColor(isEnabled() ? borderColor : BORDER_SUBTLE);
                g2.setStroke(new BasicStroke(1f));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 8, 8);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        button.setFont(FONT_BODY_BOLD);
        button.setBackground(bg);
        button.setForeground(fg);
        button.setOpaque(false);
        button.setContentAreaFilled(false);
        button.setBorderPainted(false);
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setMargin(new Insets(6, 12, 6, 12));
        return button;
    }

    public static JButton createPrimaryButton(String text) {
        return createButton(text, new Color(0x02, 0x84, 0xC7), Color.WHITE, ACCENT_CYAN);
    }

    public static JButton createSuccessButton(String text) {
        return createButton(text, new Color(0x05, 0x96, 0x69), Color.WHITE, ACCENT_EMERALD);
    }

    public static JButton createDangerButton(String text) {
        return createButton(text, new Color(0xB9, 0x1C, 0x1C), Color.WHITE, ACCENT_RED);
    }

    public static JButton createSecondaryButton(String text) {
        return createButton(text, BG_CARD_ELEVATED, TEXT_PRIMARY, BORDER_STRONG);
    }

    public static void styleScrollPane(JScrollPane scroll) {
        scroll.setBackground(BG_PANEL);
        scroll.getViewport().setBackground(BG_PANEL);
        scroll.setBorder(BorderFactory.createLineBorder(BORDER_SUBTLE, 1));
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        scroll.getHorizontalScrollBar().setUnitIncrement(18);
    }

    public static void styleInput(JComponent comp) {
        comp.setFont(FONT_BODY);
        comp.setBackground(BG_INPUT);
        comp.setForeground(TEXT_PRIMARY);
        if (comp instanceof JTextField field) {
            field.setCaretColor(ACCENT_CYAN);
            field.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(BORDER_STRONG, 1),
                    BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        } else if (comp instanceof JSpinner spinner) {
            spinner.setBorder(BorderFactory.createLineBorder(BORDER_STRONG, 1));
            if (spinner.getEditor() instanceof JSpinner.DefaultEditor ed) {
                ed.getTextField().setBackground(BG_INPUT);
                ed.getTextField().setForeground(TEXT_PRIMARY);
                ed.getTextField().setCaretColor(ACCENT_CYAN);
                ed.getTextField().setFont(FONT_MONO_MD);
            }
        } else if (comp instanceof JComboBox<?> combo) {
            combo.setBackground(BG_INPUT);
            combo.setForeground(TEXT_PRIMARY);
            combo.setPreferredSize(new Dimension(combo.getPreferredSize().width, 30));
        }
    }

    public static Color brighten(Color c, int delta) {
        return new Color(
                Math.min(255, c.getRed() + delta),
                Math.min(255, c.getGreen() + delta),
                Math.min(255, c.getBlue() + delta));
    }
}
