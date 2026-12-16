package com.locap2p.demo.trust;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.locap2p.demo.model.player.Player;
import com.locap2p.demo.model.player.Position;

class TrustModelTest {
    private static final double DELTA = 1e-9;
    private static final Player LOCAL_PLAYER = player("local", 0, 0, 0);

    @Test
    void testFirstObservationIsOnlyABaseline() {
        TrustModel model = new TrustModel();
        Player peer = player("peer", 0, 0, 1);

        model.observe(null, peer);

        assertEquals(0.0, model.calculate(LOCAL_PLAYER, peer), DELTA);
    }

    @Test
    void testNextOneCellMoveIsRewarded() {
        TrustModel model = new TrustModel();
        Player first = player("peer", 0, 0, 1);
        Player second = player("peer", 1, 0, 2);

        model.observe(null, first);
        model.observe(first, second);

        assertEquals(1.0 / 3.0, model.calculate(LOCAL_PLAYER, second), DELTA);
    }

    @Test
    void testImpossibleMovementIsPenalised() {
        TrustModel model = new TrustModel();
        Player first = player("peer", 0, 0, 1);
        Player second = player("peer", 2, 0, 2);

        model.observe(null, first);
        model.observe(first, second);

        assertEquals(-1.0 / 3.0, model.calculate(LOCAL_PLAYER, second), DELTA);
    }

    @Test
    void testSequenceGapGivesBenefitOfTheDoubt() {
        TrustModel model = new TrustModel();
        Player first = player("peer", 0, 0, 1);
        Player second = player("peer", 2, 0, 5);

        model.observe(null, first);
        model.observe(first, second);

        assertEquals(0.0, model.calculate(LOCAL_PLAYER, second), DELTA);
    }

    @Test
    void testImpossibleDistanceAcrossGapIsPenalised() {
        TrustModel model = new TrustModel();
        Player first = player("peer", 0, 0, 1);
        Player second = player("peer", 5, 0, 4);

        model.observe(null, first);
        model.observe(first, second);

        assertEquals(-1.0 / 3.0, model.calculate(LOCAL_PLAYER, second), DELTA);
    }

    @Test
    void testSamePositionWithNextSequenceIsUnobservable() {
        TrustModel model = new TrustModel();
        Player first = player("peer", 0, 0, 1);
        Player second = player("peer", 0, 0, 2);

        model.observe(null, first);
        model.observe(first, second);

        assertEquals(0.0, model.calculate(LOCAL_PLAYER, second), DELTA);
    }

    @Test
    void testStaleEventIsIgnored() {
        TrustModel model = new TrustModel();
        Player first = player("peer", 0, 0, 5);
        Player stale = player("peer", 5, 0, 4);

        model.observe(null, first);
        model.observe(first, stale);

        assertEquals(0.0, model.calculate(LOCAL_PLAYER, stale), DELTA);
    }

    @Test
    void testPeerLeftClearsReputation() {
        TrustModel model = new TrustModel();
        Player first = player("peer", 0, 0, 1);
        Player second = player("peer", 1, 0, 2);
        model.observe(null, first);
        model.observe(first, second);

        model.peerLeft("peer");

        assertEquals(0.0, model.calculate(LOCAL_PLAYER, second), DELTA);
    }

    private static Player player(String nodeId, int x, int y, long seq) {
        return new Player(nodeId, new Position(x, y), seq, 0);
    }
}
