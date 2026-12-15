package com.locap2p.demo.ui;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.swing.table.AbstractTableModel;

import com.locap2p.demo.model.player.Player;
import com.locap2p.demo.score.PeerMetric;

/**
 * Table model listing known peer players.
 */
public final class PeerTableModel extends AbstractTableModel {
    private static final String[] COLUMNS = {
        "Peer", "X", "Y", "Seq", "Distance", "Locality", "Trust", "Age"
    };
    private static final int COLUMN_PEER = 0;
    private static final int COLUMN_X = 1;
    private static final int COLUMN_Y = 2;
    private static final int COLUMN_SEQ = 3;
    private static final int COLUMN_DISTANCE = 4;
    private static final int COLUMN_LOCALITY = 5;
    private static final int COLUMN_TRUST = 6;
    private static final int COLUMN_AGE = 7;
    private static final long MILLIS_PER_SECOND = 1_000L;
    private static final double MILLIS_PER_SECOND_DOUBLE = 1_000.0;

    private Player localPlayer;
    private List<Player> peerPlayers = List.of();
    private Map<PeerMetric, Map<String, Double>> scores = Map.of();

    public void setPlayers(
            Player localPlayer,
            List<Player> peerPlayers,
            Map<PeerMetric, Map<String, Double>> scores) {

        this.localPlayer = localPlayer;
        this.peerPlayers = List.copyOf(peerPlayers);
        this.scores = Map.copyOf(scores);
        fireTableDataChanged();
    }

    @Override
    public int getRowCount() {
        return peerPlayers.size();
    }

    @Override
    public int getColumnCount() {
        return COLUMNS.length;
    }

    @Override
    public String getColumnName(int column) {
        return COLUMNS[column];
    }

    @Override
    public Object getValueAt(int rowIndex, int columnIndex) {
        Player peerPlayer = peerPlayers.get(rowIndex);

        return switch (columnIndex) {
            case COLUMN_PEER -> peerPlayer.nodeId();
            case COLUMN_X -> Integer.toString(peerPlayer.position().x());
            case COLUMN_Y -> Integer.toString(peerPlayer.position().y());
            case COLUMN_SEQ -> Long.toString(peerPlayer.seq());
            case COLUMN_DISTANCE -> formatDistance(peerPlayer);
            case COLUMN_LOCALITY -> formatScore(PeerMetric.LOCALITY, peerPlayer);
            case COLUMN_TRUST -> formatScore(PeerMetric.TRUST, peerPlayer);
            case COLUMN_AGE -> formatAge(peerPlayer.ageMillis(System.nanoTime()));
            default -> "";
        };
    }

    private String formatDistance(Player peerPlayer) {
        if (localPlayer == null) {
            return "-";
        }

        double distance = localPlayer.position().distanceTo(peerPlayer.position());
        return String.format(Locale.ROOT, "%.1f", distance);
    }

    private String formatScore(PeerMetric metric, Player peerPlayer) {
        Map<String, Double> metricScores = scores.getOrDefault(metric, Map.of());
        Double score = metricScores.get(peerPlayer.nodeId());
        return score == null
                ? "-"
                : String.format(Locale.ROOT, "%.2f", score);
    }

    private static String formatAge(long ageMillis) {
        if (ageMillis < MILLIS_PER_SECOND) {
            return ageMillis + "ms";
        }

        return String.format(
                Locale.ROOT,
                "%.1fs",
                ageMillis / MILLIS_PER_SECOND_DOUBLE);
    }
}
