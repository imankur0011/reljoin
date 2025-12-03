package com.adbs.reljoin.metrics;

import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
public class MetricEntry {

    // Basic identification
    private String strategy;
    private String leftTable;
    private String rightTable;

    // Timing information
    private Instant startWallClock;
    private Instant endWallClock;
    private long startTimeNs;
    private long endTimeNs;
    private double elapsedMs;

    // Table statistics
    private long leftRowCount;
    private long rightRowCount;
    private long leftSizeBytes;
    private long rightSizeBytes;

    // Cost model values
    private double broadcastCost;
    private double shuffleHashCost;
    private double shuffleSortCost;

    // Skew awareness metrics
    private double leftSkewFactor;
    private double rightSkewFactor;
    private double maxSkewFactor;
    private boolean skewDetected;
    private double skewPenaltyApplied;
    private boolean skewAwarenessEnabled;

    // Results
    private int resultSize;

    public MetricEntry() {
        this.startWallClock = Instant.now();
        this.startTimeNs = System.nanoTime();
        this.leftSkewFactor = 1.0;
        this.rightSkewFactor = 1.0;
        this.maxSkewFactor = 1.0;
        this.skewDetected = false;
        this.skewPenaltyApplied = 0.0;
        this.skewAwarenessEnabled = false;
    }

    public void computeElapsed() {
        this.endWallClock = Instant.now();
        this.endTimeNs = System.nanoTime();
        this.elapsedMs = (endTimeNs - startTimeNs) / 1_000_000.0;
    }

    public void setSkewMetrics(double leftSkew, double rightSkew, boolean skewAwarenessEnabled) {
        this.leftSkewFactor = leftSkew;
        this.rightSkewFactor = rightSkew;
        this.maxSkewFactor = Math.max(leftSkew, rightSkew);
        this.skewDetected = maxSkewFactor > 2.0; // Threshold for skew detection
        this.skewAwarenessEnabled = skewAwarenessEnabled;
    }

    public void setSkewPenalty(double penalty) {
        this.skewPenaltyApplied = penalty;
    }

    @Override
    public String toString() {
        return String.format(
                "MetricEntry{strategy='%s', elapsedMs=%.2f, resultSize=%d, skew=%.2f, penalty=%.2f}",
                strategy, elapsedMs, resultSize, maxSkewFactor, skewPenaltyApplied
        );
    }
}