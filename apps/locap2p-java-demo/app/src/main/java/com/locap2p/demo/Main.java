package com.locap2p.demo;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import com.locap2p.demo.config.FrameworkConfigLoader;
import com.locap2p.demo.ipc.FrameworkClient;
import com.locap2p.demo.ipc.Protocol;
import com.locap2p.demo.model.config.FrameworkConfig;
import com.locap2p.demo.model.ipc.FrameworkEvent;
import com.locap2p.demo.model.ipc.FrameworkFrame;
import com.locap2p.demo.model.player.Direction;
import com.locap2p.demo.model.player.Player;
import com.locap2p.demo.model.player.Position;
import com.locap2p.demo.model.player.PositionEvent;
import com.locap2p.demo.model.score.PeerScoreUpdate;
import com.locap2p.demo.run.RandomWalker;
import com.locap2p.demo.ui.GameWindow;
import com.locap2p.demo.ui.InspectorWindow;

/**
 * Command-line entry point for the demo application.
 */
public final class Main {
    private Main() {
    }

    public static void main(String[] args) throws Exception {
        Arguments arguments = parseArguments(args);
        if (arguments == null) {
            printUsage();
            System.exit(2);
            return;
        }

        if (arguments.headless()) {
            System.setProperty("java.awt.headless", "true");
        }

        Path hostBinary = arguments.hostBinary().toAbsolutePath().normalize();
        if (!Files.isExecutable(hostBinary)) {
            System.err.println("framework host not found at " + hostBinary);
            System.err.println("build it with: cargo build -p locap2p-ipc-host");
            System.exit(1);
            return;
        }

        FrameworkConfig config;
        try {
            config = FrameworkConfigLoader.load(arguments.config());
        } catch (IOException | IllegalArgumentException error) {
            System.err.println("failed to load configuration: " + error.getMessage());
            System.exit(1);
            return;
        }

        try (FrameworkClient client = FrameworkClient.start(hostBinary, config)) {
            ApplicationState state = new ApplicationState(
                    client.nodeId(),
                    new Position(0, 0));
            client.listen(message -> handleFrameworkMessage(client, state, message));
            Runtime.getRuntime().addShutdownHook(
                    new Thread(client::close, "locap2p-shutdown"));

            System.out.println("Node: " + client.nodeId());
            System.out.println("Session: " + config.application().session());
            System.out.println("Commands: up, down, left, right, quit");

            if (!arguments.headless()) {
                InspectorWindow.start(state, config.application().session());
                GameWindow.start(
                        state,
                        direction -> moveSafely(client, state, direction));
            }

            if (arguments.random()) {
                new RandomWalker(client::publish).run(state.localPlayer().position());
            } else {
                readCommands(client, state);
            }
        }
    }

    static Arguments parseArguments(String[] args) {
        Path hostBinary = null;
        Path config = null;
        boolean headless = false;
        boolean random = false;

        for (int index = 0; index < args.length; index++) {
            switch (args[index]) {
                case "--host-bin" -> {
                    if (index + 1 >= args.length) {
                        return null;
                    }
                    hostBinary = Path.of(args[++index]);
                }
                case "--config" -> {
                    if (index + 1 >= args.length) {
                        return null;
                    }
                    config = Path.of(args[++index]);
                }
                case "--headless" -> headless = true;
                case "--random" -> random = true;
                default -> {
                    return null;
                }
            }
        }

        if (hostBinary == null || config == null) {
            return null;
        }
        return new Arguments(hostBinary, config, headless, random);
    }

    private static void printUsage() {
        System.err.println(
                "usage: locap2p-java-demo --host-bin <path> --config <path>"
                        + " [--headless] [--random]");
    }

    record Arguments(Path hostBinary, Path config, boolean headless, boolean random) {
    }

    private static void readCommands(
        FrameworkClient client,
        ApplicationState state) throws IOException {

        BufferedReader input = new BufferedReader(
                new InputStreamReader(System.in, StandardCharsets.UTF_8));

        String line;
        while ((line = input.readLine()) != null) {
            String command = line.trim().toLowerCase(Locale.ROOT);
            if (command.isEmpty()) {
                continue;
            }

            switch (command) {
                case "quit" -> {
                    return;
                }
                case "up" -> move(client, state, Direction.UP);
                case "down" -> move(client, state, Direction.DOWN);
                case "left" -> move(client, state, Direction.LEFT);
                case "right" -> move(client, state, Direction.RIGHT);
                default -> System.out.println("unknown command: " + command);
            }
        }
    }

    private static void move(
        FrameworkClient client,
        ApplicationState state,
        Direction direction) throws IOException {

        Position next = state.localPlayer().position().movedBy(direction);
        client.publish(next);
    }

    private static void moveSafely(
        FrameworkClient client,
        ApplicationState state,
        Direction direction) {

        try {
            move(client, state, direction);
        } catch (IOException error) {
            System.err.printf("move failed: %s%n", error.getMessage());
        }
    }

    private static void handleFrameworkMessage(
            FrameworkClient client,
            ApplicationState state,
            FrameworkFrame message) {

        switch (message) {
            case FrameworkFrame.Event event ->
                    handleEvent(client, state, event.event());
            case FrameworkFrame.PeerJoined joined -> {
                state.peerPlayerJoined(joined.nodeId());
                System.out.printf("peer joined: %s%n", joined.nodeId());
            }
            case FrameworkFrame.PeerLeft left -> {
                state.peerPlayerLeft(left.nodeId());
                System.out.printf("peer left: %s%n", left.nodeId());
            }
            case FrameworkFrame.Error error ->
                    System.err.printf("framework error: %s%n", error.message());
            case FrameworkFrame.Ready ignored -> {
            }
        }
    }

    private static void handleEvent(
            FrameworkClient client,
            ApplicationState state,
            FrameworkEvent frameworkEvent) {

        try {
            PositionEvent event = Protocol.parsePositionEvent(frameworkEvent);
            if (!state.apply(event)) {
                return;
            }

            if (state.isLocal(event.author())) {
                Player localPlayer = state.localPlayer();
                System.out.printf(
                        "you: (%d, %d)%n",
                        localPlayer.position().x(),
                        localPlayer.position().y());
            } else {
                System.out.printf(
                        "peer %s: (%d, %d)%n",
                        event.author(),
                        event.position().x(),
                        event.position().y());
            }

            sendScoreUpdates(client, state);
        } catch (IOException | IllegalArgumentException error) {
            System.err.printf(
                    "ignored malformed event from %s: %s%n",
                    frameworkEvent.author(),
                    error.getMessage());
        }
    }

    private static void sendScoreUpdates(FrameworkClient client, ApplicationState state) {
        for (PeerScoreUpdate update : state.drainScoreUpdates()) {
            try {
                client.setScore(update.metric(), update.peerId(), update.score());
            } catch (IOException error) {
                System.err.printf(
                        "%s update failed: %s%n",
                        update.metric().name().toLowerCase(Locale.ROOT),
                        error.getMessage());
            }
        }
    }
}
