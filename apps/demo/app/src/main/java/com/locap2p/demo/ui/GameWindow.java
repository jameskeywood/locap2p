package com.locap2p.demo.ui;

import java.awt.BorderLayout;
import java.awt.GraphicsEnvironment;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.Locale;
import java.util.function.Consumer;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.WindowConstants;

import com.locap2p.demo.ApplicationState;
import com.locap2p.demo.model.player.Direction;
import com.locap2p.demo.model.player.Player;

/**
 * Game window showing the local player and nearby peer players.
 */
public final class GameWindow {
    private static final int REFRESH_MILLIS = 250;
    private static final int WINDOW_SIZE = 640;
    private static final int STATUS_PADDING = 8;

    private final ApplicationState state;
    private final Consumer<Direction> mover;
    private final JFrame frame;
    private final JLabel status;
    private final MapPanel mapPanel;
    private Timer timer;

    private GameWindow(ApplicationState state, Consumer<Direction> mover) {
        this.state = state;
        this.mover = mover;
        this.mapPanel = new MapPanel();
        this.status = new JLabel();
        this.frame = new JFrame("locap2p game");

        status.setBorder(BorderFactory.createEmptyBorder(
                STATUS_PADDING,
                STATUS_PADDING,
                STATUS_PADDING,
                STATUS_PADDING));

        frame.setDefaultCloseOperation(WindowConstants.HIDE_ON_CLOSE);
        frame.setLayout(new BorderLayout());
        frame.add(status, BorderLayout.NORTH);
        frame.add(mapPanel, BorderLayout.CENTER);
        frame.setSize(WINDOW_SIZE, WINDOW_SIZE);
        frame.setLocationByPlatform(true);
        installKeyBindings();
    }

    public static void start(ApplicationState state, Consumer<Direction> mover) {
        if (GraphicsEnvironment.isHeadless()) {
            System.err.println(
                    "display unavailable; continuing without the game window");
            return;
        }

        SwingUtilities.invokeLater(() -> {
            GameWindow window = new GameWindow(state, mover);
            window.refresh();
            window.frame.setVisible(true);
            window.startRefreshTimer();
        });
    }

    private void installKeyBindings() {
        bind(KeyEvent.VK_W, Direction.UP);
        bind(KeyEvent.VK_A, Direction.LEFT);
        bind(KeyEvent.VK_S, Direction.DOWN);
        bind(KeyEvent.VK_D, Direction.RIGHT);
    }

    private void bind(int keyCode, Direction direction) {
        String actionKey = "move-" + direction.name().toLowerCase(Locale.ROOT);
        JComponent root = frame.getRootPane();

        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(keyCode, 0), actionKey);
        root.getActionMap().put(actionKey, new MoveAction(direction));
    }

    private void startRefreshTimer() {
        timer = new Timer(REFRESH_MILLIS, event -> refresh());
        timer.start();
    }

    private void refresh() {
        Player localPlayer = state.localPlayer();

        status.setText(String.format(
                "you (%d, %d)",
                localPlayer.position().x(),
                localPlayer.position().y()));
        mapPanel.setPlayers(localPlayer, state.peerPlayers());
    }

    private final class MoveAction extends AbstractAction {
        private final Direction direction;

        private MoveAction(Direction direction) {
            this.direction = direction;
        }

        @Override
        public void actionPerformed(ActionEvent event) {
            mover.accept(direction);
        }
    }
}
