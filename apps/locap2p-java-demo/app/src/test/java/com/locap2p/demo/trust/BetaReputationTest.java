package com.locap2p.demo.trust;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class BetaReputationTest {
    private static final double DELTA = 1e-9;

    @Test
    void testNeutralWithoutEvidence() {
        assertEquals(0.0, new BetaReputation().score(), DELTA);
    }

    @Test
    void testGoodEvidenceRaisesScore() {
        BetaReputation reputation = new BetaReputation();

        reputation.recordGood();

        assertEquals(1.0 / 3.0, reputation.score(), DELTA);
    }

    @Test
    void testBadEvidenceLowersScore() {
        BetaReputation reputation = new BetaReputation();

        reputation.recordBad();

        assertEquals(-1.0 / 3.0, reputation.score(), DELTA);
    }

    @Test
    void testBalancedEvidenceIsNeutral() {
        BetaReputation reputation = new BetaReputation();
        reputation.recordGood();
        reputation.recordGood();
        reputation.recordGood();
        reputation.recordBad();
        reputation.recordBad();
        reputation.recordBad();

        assertEquals(0.0, reputation.score(), DELTA);
    }
}
