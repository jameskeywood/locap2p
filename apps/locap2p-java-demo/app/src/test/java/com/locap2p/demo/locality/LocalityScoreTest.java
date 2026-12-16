package com.locap2p.demo.locality;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.locap2p.demo.model.player.Position;

class LocalityScoreTest {
    @Test
    void testSamePositionScoresOne() {
        Position position = new Position(3, 4);

        assertEquals(1.0, LocalityScore.between(position, position));
    }

    @Test
    void testScoreDecreasesWithDistance() {
        Position origin = new Position(0, 0);
        double near = LocalityScore.between(origin, new Position(1, 0));
        double far = LocalityScore.between(origin, new Position(1_000, 0));

        assertTrue(near > far);
        assertTrue(far < 0.01);
        assertTrue(far > 0.0);
    }

    @Test
    void testScoreIsSymmetric() {
        Position first = new Position(1, 2);
        Position second = new Position(5, 7);

        assertEquals(
                LocalityScore.between(first, second),
                LocalityScore.between(second, first));
    }
}
