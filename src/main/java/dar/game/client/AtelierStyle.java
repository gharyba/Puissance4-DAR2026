package dar.game.client;

import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.RenderingHints;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;

final class AtelierStyle {
    static final Color PAPER = new Color(0xfbf4e6);
    static final Color PANEL = new Color(0xf9efdc);
    static final Color LINE = new Color(0xcebd9d);
    static final Color INK = new Color(0x292b23);
    static final Color MUTED = new Color(0x5a5647);
    static final Color GREEN = new Color(0x225346);
    static final Color BOARD = new Color(0x285a4d);
    static final Color HOLE = new Color(0x174039);
    static final Color RED = new Color(0xe65c50);
    static final Color YELLOW = new Color(0xf2c458);
    static final Color ERROR = new Color(0x8a352c);

    private AtelierStyle() { }

    static JPanel panel(LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setOpaque(false);
        return panel;
    }

    static Font font(int size, boolean bold) {
        return new Font(Font.DIALOG, bold ? Font.BOLD : Font.PLAIN, size);
    }

    static JLabel label(String text, int size, boolean bold) {
        JLabel label = new JLabel(text);
        label.setFont(font(size, bold));
        label.setForeground(INK);
        return label;
    }

    static JLabel title(String text, int size) {
        JLabel label = label(text, size, true);
        label.setFont(new Font("Georgia", Font.BOLD, size));
        return label;
    }

    static JButton button(String text, boolean primary) {
        return new AtelierButton(text, primary);
    }

    static Icon chip(Color color) {
        return new Icon() {
            @Override public int getIconWidth() { return 14; }
            @Override public int getIconHeight() { return 14; }
            @Override public void paintIcon(Component owner, Graphics graphics, int x, int y) {
                Graphics2D g = (Graphics2D) graphics.create();
                smooth(g);
                g.setColor(color);
                g.fillOval(x, y, 14, 14);
                g.dispose();
            }
        };
    }

    static void smooth(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    }

    private static final class AtelierButton extends JButton {
        private static final long serialVersionUID = 1L;
        private final boolean primary;

        private AtelierButton(String text, boolean primary) {
            super(text);
            this.primary = primary;
            setFont(font(12, true));
            setContentAreaFilled(false);
            setBorder(BorderFactory.createEmptyBorder(8, 11, 8, 11));
            setOpaque(false);
            setFocusPainted(false);
            setRolloverEnabled(true);
            setForeground(primary ? PAPER : INK);
        }

        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            smooth(g);
            Color background;
            if (primary) {
                background = !isEnabled() ? new Color(0xdce4d8)
                        : getModel().isPressed() ? new Color(0x153c32)
                        : getModel().isRollover() ? new Color(0x31685a) : GREEN;
            } else {
                background = getModel().isRollover() && isEnabled() ? new Color(0xeee2ca) : PANEL;
            }
            g.setColor(background);
            g.fillRoundRect(0, 0, getWidth(), getHeight(), 11, 11);
            if (!primary || isFocusOwner()) {
                g.setColor(isFocusOwner() ? GREEN : LINE);
                g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 11, 11);
            }
            if (isFocusOwner() && primary) {
                g.setColor(PAPER);
                g.drawRoundRect(2, 2, getWidth() - 5, getHeight() - 5, 8, 8);
            }
            g.dispose();
            super.paintComponent(graphics);
        }
    }
}
