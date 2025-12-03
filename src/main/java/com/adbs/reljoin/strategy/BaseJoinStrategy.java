package com.adbs.reljoin.strategy;

import com.adbs.reljoin.cost.DynamicCostModel;
import com.adbs.reljoin.cost.SkewAwareJoinOptimizer;
import com.adbs.reljoin.db.QueryExecutor;
import com.adbs.reljoin.metrics.GlobalMetricsCollector;
import com.adbs.reljoin.metrics.MetricEntry;
import com.adbs.reljoin.metrics.MetricsRecorder;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;

public abstract class BaseJoinStrategy implements JoinStrategy {

    @Autowired
    protected QueryExecutor queryExecutor;

    @Autowired
    protected MetricsRecorder metricsRecorder;

    @Autowired
    protected GlobalMetricsCollector globalMetricsCollector;

    @Autowired
    protected DynamicCostModel costModel;

    @Autowired
    protected SkewAwareJoinOptimizer skewAwareJoinOptimizer;

    protected MetricEntry createMetricEntry(String leftTable, String rightTable) {
        MetricEntry metric = new MetricEntry();
        metric.setStrategy(getName());
        metric.setLeftTable(leftTable);
        metric.setRightTable(rightTable);
        metric.setStartWallClock(Instant.now());
        metric.setStartTimeNs(System.nanoTime());
        return metric;
    }

    protected void completeMetricEntry(MetricEntry metric, long resultSize,
                                       long leftRows, long rightRows,
                                       long leftSize, long rightSize,
                                       double broadcastCost, double shuffleHashCost,
                                       double shuffleSortCost,
                                       String leftKey, String rightKey,
                                       int leftNode, int rightNode) {

        metric.setLeftRowCount(leftRows);
        metric.setRightRowCount(rightRows);
        metric.setLeftSizeBytes(leftSize);
        metric.setRightSizeBytes(rightSize);
        metric.setBroadcastCost(broadcastCost);
        metric.setShuffleHashCost(shuffleHashCost);
        metric.setShuffleSortCost(shuffleSortCost);
        metric.setResultSize((int) resultSize);

        if (costModel.isSkewAwarenessEnabled()) {
            try {
                double leftSkew = skewAwareJoinOptimizer.detectKeySkew(metric.getLeftTable(), leftKey, leftNode);
                double rightSkew = skewAwareJoinOptimizer.detectKeySkew(metric.getRightTable(), rightKey, rightNode);
                metric.setSkewMetrics(leftSkew, rightSkew, true);

                // Calculate skew penalty for the selected strategy
                double selectedCost = getSelectedCost(metric);

                double skewAdjustedCost = skewAwareJoinOptimizer.calculateSkewAdjustedCost(
                        metric.getStrategy(),
                        selectedCost,
                        metric.getLeftTable(),
                        metric.getRightTable(),
                        leftKey,
                        rightKey,
                        leftNode,
                        rightNode
                );

                double skewPenalty = skewAdjustedCost - selectedCost;
                metric.setSkewPenalty(skewPenalty);

            } catch (Exception e) {
                System.err.println("Skew detection failed for metrics: " + e.getMessage());
                metric.setSkewMetrics(1.0, 1.0, false);
            }
        } else {
            metric.setSkewMetrics(1.0, 1.0, false);
        }

        metric.computeElapsed();

        // Store in global collector for analysis
        globalMetricsCollector.addMetric(metric);

        // Write to CSV only (no console printing)
        metricsRecorder.writeToCsv(metric);
    }

    // Overload 2: Complete with minimal info (for error cases)
    protected void completeMetricEntry(MetricEntry metric, long resultSize) {
        metric.setResultSize((int) resultSize);
        metric.computeElapsed();

        // Store in global collector for analysis
        globalMetricsCollector.addMetric(metric);

        // Write to CSV only (no console printing)
        metricsRecorder.writeToCsv(metric);
    }

    private double getSelectedCost(MetricEntry metric) {
        if (metric.getStrategy() == null) return 0.0;
        return switch (metric.getStrategy()) {
            case "BROADCAST_HASH" -> metric.getBroadcastCost();
            case "SHUFFLE_HASH" -> metric.getShuffleHashCost();
            case "SHUFFLE_SORT" -> metric.getShuffleSortCost();
            default -> 0.0;
        };
    }
}