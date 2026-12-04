package dar.game.client;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import javax.swing.JPanel;

final class AtelierBoard extends JPanel {
    private static final long serialVersionUID = 1L;
    static final int INSET = 13;
    private int[][] board = new int[6][7];

    AtelierBoard(int width) {
        setOpaque(false);
        setPreferredSize(new Dimension(width, width * 6 / 7));
        getAccessibleContext().setAccessibleName("Plateau de jeu");
    }

    void showBoard(int[][] board) {
        this.board = board;
        repaint();
    }

    boolean columnIsFull(int column) {
        return board[0][column] != 0;
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        AtelierStyle.smooth(g);
        g.setColor(AtelierStyle.BOARD);
        g.fillRoundRect(0, 0, getWidth(), getHeight(), 22, 22);
        double width = (getWidth() - INSET * 2) / 7.0;
        double height = (getHeight() - INSET * 2) / 6.0;
        int diameter = Math.max(0, (int) (Math.min(width, height) - 7));
        for (int row = 0; row < 6; row++) {
            for (int col = 0; col < 7; col++) {
                int x = (int) Math.round(INSET + (col + .5) * width - diameter / 2.0);
                int y = (int) Math.round(INSET + (row + .5) * height - diameter / 2.0);
                paintCell(g, x, y, diameter, board[row][col]);
            }
        }
        g.dispose();
    }

    private static void paintCell(Graphics2D g, int x, int y, int size, int player) {
        Color fill = player == 1 ? AtelierStyle.RED : player == 2 ? AtelierStyle.YELLOW : AtelierStyle.HOLE;
        g.setColor(fill);
        g.fillOval(x, y, size, size);
        g.setColor(new Color(0, 0, 0, 36));
        g.drawOval(x, y, size - 1, size - 1);
        if (player != 0 && size >= 14) {
            int inset = size / 6;
            g.setColor(new Color(255, 250, 234, 116));
            g.drawOval(x + inset, y + inset, size - 2 * inset - 1, size - 2 * inset - 1);
        }
    }
}
