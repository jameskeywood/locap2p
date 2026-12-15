package com.locap2p.demo.trust;

/**
 * Two running pseudo-counts for one peer's Beta reputation.
 */
public final class BetaReputation {
    private long good;
    private long bad;

    public void recordGood() {
        good++;
    }

    public void recordBad() {
        bad++;
    }

    /**
     * Returns the reputation in `[-1, 1]`.
     *
     * The `+ 2` acts as two neutral prior observations, so a peer with no
     * evidence starts at zero.
     */
    public double score() {
        return (good - bad) / (double) (good + bad + 2);
    }
}
