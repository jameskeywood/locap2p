package com.locap2p.demo.ui;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.util.List;

import javax.swing.JPanel;

import com.locap2p.demo.model.player.Player;
import com.locap2p.demo.model.player.Position;

/**
 * Draws the local player and peer players inside a fixed viewport.
 */
public final class MapPanel extends JPanel {
    private static final Color BACKGROUND = new Color(0xF7F7F2);
    private static final Color GRID_COLOR = new Color(0xDCDCD4);
    private static final Color LOCAL_COLOR = new Color(0x2E7D32);
    private static final Color PEER_COLOR = new Color(0x1565C0);
    private static final int VIEW_RADIUS = 10;
    private static final int VIEW_SIZE = VIEW_RADIUS * 2 + 1;
    private static final int GRID_SPACING = 4;
    private static final double CELL_CENTER_OFFSET = 0.5;
    private static final double NODE_RADIUS = 7.0;
    private static final double LABEL_OFFSET_X = 3.0;
    private static final double LABEL_OFFSET_Y = 4.0;
    private static final int LABEL_LENGTH = 8;

    private Player localPlayer;
    private List<Player> peerPlayers = List.of();

    public MapPanel() {
        setBackground(BACKGROUND);
    }

    public void setPlayers(Player localPlayer, List<Player> peerPlayers) {
        this.localPlayer = localPlayer;
        this.peerPlayers = List.copyOf(peerPlayers);
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);

        if (localPlayer == null) {
            return;
        }

        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);

            Viewport viewport = Viewport.forPanel(
                    getWidth(),
                    getHeight(),
                    localPlayer.position());
            drawGrid(g, viewport);
            drawPlayers(g, viewport);
        } finally {
            g.dispose();
        }
    }

    private void drawGrid(Graphics2D g, Viewport viewport) {
        g.setColor(GRID_COLOR);

        int firstCellX = viewport.centerX() - VIEW_RADIUS;
        int lastCellX = viewport.centerX() + VIEW_RADIUS;
        for (int cellX = firstGridLine(firstCellX);
                cellX <= lastCellX;
                cellX += GRID_SPACING) {

            int x = (int) Math.round(viewport.x(cellX));
            g.drawLine(x, 0, x, getHeight());
        }

        int firstCellY = viewport.centerY() - VIEW_RADIUS;
        int lastCellY = viewport.centerY() + VIEW_RADIUS;
        for (int cellY = firstGridLine(firstCellY);
                cellY <= lastCellY;
                cellY += GRID_SPACING) {

            int y = (int) Math.round(viewport.y(cellY));
            g.drawLine(0, y, getWidth(), y);
        }
    }

    private static int firstGridLine(int cell) {
        return Math.floorDiv(cell, GRID_SPACING) * GRID_SPACING;
    }

    private void drawPlayers(Graphics2D g, Viewport viewport) {
        for (Player peerPlayer : peerPlayers) {
            if (!viewport.contains(peerPlayer.position())) {
                continue;
            }

            drawNode(
                    g,
                    viewport.x(peerPlayer.position().x()),
                    viewport.y(peerPlayer.position().y()),
                    PEER_COLOR,
                    label(peerPlayer.nodeId()));
        }

        drawNode(
                g,
                viewport.x(localPlayer.position().x()),
                viewport.y(localPlayer.position().y()),
                LOCAL_COLOR,
                "you");
    }

    private static void drawNode(
            Graphics2D g,
            double x,
            double y,
            Color color,
            String label) {

        g.setColor(color);
        g.fill(new Ellipse2D.Double(
                x - NODE_RADIUS,
                y - NODE_RADIUS,
                NODE_RADIUS * 2.0,
                NODE_RADIUS * 2.0));
        g.drawString(
                label,
                (float) (x + NODE_RADIUS + LABEL_OFFSET_X),
                (float) (y + LABEL_OFFSET_Y));
    }

    private static String label(String nodeId) {
        if (nodeId.length() <= LABEL_LENGTH) {
            return nodeId;
        }

        return nodeId.substring(0, LABEL_LENGTH);
    }

    private record Viewport(
            int centerX,
            int centerY,
            double cellSize,
            double originX,
            double originY) {

        static Viewport forPanel(int width, int height, Position center) {
            double cellSize = Math.min(width, height) / (double) VIEW_SIZE;
            double originX = (width - cellSize * VIEW_SIZE) / 2.0;
            double originY = (height - cellSize * VIEW_SIZE) / 2.0;

            return new Viewport(
                    center.x(),
                    center.y(),
                    cellSize,
                    originX,
                    originY);
        }

        boolean contains(Position position) {
            return Math.abs(position.x() - centerX) <= VIEW_RADIUS
                    && Math.abs(position.y() - centerY) <= VIEW_RADIUS;
        }

        double x(double worldX) {
            return originX
                    + (VIEW_RADIUS + (worldX - centerX) + CELL_CENTER_OFFSET) * cellSize;
        }

        double y(double worldY) {
            return originY
                    + (VIEW_RADIUS - (worldY - centerY) + CELL_CENTER_OFFSET) * cellSize;
        }
    }
}
