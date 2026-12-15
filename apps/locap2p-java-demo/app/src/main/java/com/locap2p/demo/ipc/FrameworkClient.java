package com.locap2p.demo.ipc;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import com.locap2p.demo.model.config.FrameworkConfig;
import com.locap2p.demo.model.ipc.ApplicationFrame;
import com.locap2p.demo.model.ipc.FrameworkFrame;
import com.locap2p.demo.score.PeerMetric;

/**
 * Manages the framework host process and its IPC connection.
 */
public final class FrameworkClient implements AutoCloseable {
    private static final long SHUTDOWN_TIMEOUT_SECONDS = 2;

    private final Process process;
    private final IpcSocket socket;
    private final String nodeId;
    private boolean closed;

    private FrameworkClient(Process process, IpcSocket socket, String nodeId) {
        this.process = Objects.requireNonNull(process, "process");
        this.socket = Objects.requireNonNull(socket, "socket");
        this.nodeId = Objects.requireNonNull(nodeId, "nodeId");
    }

    public static FrameworkClient start(
        Path hostBinary,
        FrameworkConfig config) throws IOException {

        IpcSocket socket = IpcSocket.listen();
        Process process = null;

        try {
            process = new ProcessBuilder(
                hostBinary.toString(),
                "--ipc-socket", socket.path().toString())
                .redirectError(ProcessBuilder.Redirect.INHERIT)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .start();
            process.getOutputStream().close();

            socket.accept(process);
            socket.writeLine(Protocol.encode(new ApplicationFrame.Configure(config)));

            String readyLine = socket.readLine();
            if (readyLine == null) {
                throw new IOException("framework host exited before becoming ready");
            }

            FrameworkFrame first = Protocol.parseFrameworkFrame(readyLine);
            if (first instanceof FrameworkFrame.Error error) {
                throw new IOException(
                        "framework host rejected configuration: " + error.message());
            }
            if (!(first instanceof FrameworkFrame.Ready ready)) {
                throw new IOException("expected ready frame but received: " + first);
            }

            FrameworkClient client = new FrameworkClient(process, socket, ready.nodeId());
            process = null;
            return client;
        }
        catch (IOException | RuntimeException error) {
            if (process != null) {
                process.destroyForcibly();
            }
            socket.close();
            throw error;
        }
    }

    public String nodeId() {
        return nodeId;
    }

    public synchronized void listen(Consumer<FrameworkFrame> listener) {
        Thread.ofVirtual()
                .name("locap2p-ipc-reader")
                .start(() -> readFrames(listener));
    }

    public synchronized void publish(Object payload) throws IOException {
        socket.writeLine(Protocol.encode(new ApplicationFrame.Publish(payload)));
    }

    public synchronized void setScore(PeerMetric metric, String nodeId, double score)
            throws IOException {

        ApplicationFrame frame = switch (metric) {
            case LOCALITY -> new ApplicationFrame.Locality(nodeId, score);
            case TRUST -> new ApplicationFrame.Trust(nodeId, score);
        };

        socket.writeLine(Protocol.encode(frame));
    }

    @Override
    public synchronized void close() {
        if (closed) {
            return;
        }
        closed = true;

        try {
            socket.shutdownOutput();
        } catch (IOException ignored) {
        }

        try {
            if (!process.waitFor(SHUTDOWN_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                process.destroyForcibly();
            }
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            process.destroyForcibly();
        } finally {
            socket.close();
        }
    }

    private void readFrames(Consumer<FrameworkFrame> listener) {
        try {
            String line;
            while ((line = socket.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }

                try {
                    listener.accept(Protocol.parseFrameworkFrame(line));
                } catch (IOException | RuntimeException error) {
                    System.err.printf("invalid IPC frame: %s%n", error.getMessage());
                }
            }
        } catch (IOException error) {
            System.err.printf("IPC reader stopped: %s%n", error.getMessage());
        }
    }
}
