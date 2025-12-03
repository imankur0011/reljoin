package com.adbs.reljoin.metrics;

import org.springframework.stereotype.Component;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Component
public class MetricsRecorder {

    private static final String CSV_FILE = "results/reljoin_analysis.csv";
    private boolean headerWritten = false;
    private final DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public MetricsRecorder() {
        ensureDirectory();
    }

    public void writeToCsv(MetricEntry metric) {
        ensureDirectory();

        try (FileWriter writer = new FileWriter(CSV_FILE, true)) {
            if (!headerWritten) {
                writer.append("timestamp,strategy,left_table,right_table,elapsed_ms,")
                        .append("left_rows,right_rows,left_size_bytes,right_size_bytes,")
                        .append("result_size,broadcast_cost,shuffle_hash_cost,shuffle_sort_cost,")
                        .append("relative_size,selected_cost,min_cost,is_optimal,successful,cross_node,performance_ratio,")
                        .append("left_skew,right_skew,max_skew,skew_detected,skew_penalty,skew_awareness_enabled\n");
                headerWritten = true;
            }

            // Write data row
            String timestamp = LocalDateTime.now().format(formatter);

            double relativeSize = (double) Math.max(metric.getLeftSizeBytes(), metric.getRightSizeBytes())
                    / Math.min(metric.getLeftSizeBytes(), metric.getRightSizeBytes());

            double selectedCost = getSelectedCost(metric);
            double minCost = getMinCost(metric);
            boolean isOptimal = Math.abs(selectedCost - minCost) < 0.01;
            boolean successful = metric.getResultSize() > 0;
            boolean crossNode = metric.getLeftTable() != null && metric.getRightTable() != null &&
                    !(metric.getLeftTable().contains("orders_node") &&
                            metric.getRightTable().contains("orders_node"));
            double performanceRatio = minCost > 0 ? selectedCost / minCost : 1.0;

            writer.append(timestamp).append(",")
                    .append(metric.getStrategy() != null ? metric.getStrategy() : "").append(",")
                    .append(metric.getLeftTable() != null ? metric.getLeftTable() : "").append(",")
                    .append(metric.getRightTable() != null ? metric.getRightTable() : "").append(",")
                    .append(String.valueOf(metric.getElapsedMs())).append(",")
                    .append(String.valueOf(metric.getLeftRowCount())).append(",")
                    .append(String.valueOf(metric.getRightRowCount())).append(",")
                    .append(String.valueOf(metric.getLeftSizeBytes())).append(",")
                    .append(String.valueOf(metric.getRightSizeBytes())).append(",")
                    .append(String.valueOf(metric.getResultSize())).append(",")
                    .append(String.valueOf(metric.getBroadcastCost())).append(",")
                    .append(String.valueOf(metric.getShuffleHashCost())).append(",")
                    .append(String.valueOf(metric.getShuffleSortCost())).append(",")
                    .append(String.valueOf(relativeSize)).append(",")
                    .append(String.valueOf(selectedCost)).append(",")
                    .append(String.valueOf(minCost)).append(",")
                    .append(String.valueOf(isOptimal)).append(",")
                    .append(String.valueOf(successful)).append(",")
                    .append(String.valueOf(crossNode)).append(",")
                    .append(String.valueOf(performanceRatio)).append(",")
                    .append(String.format("%.2f", metric.getLeftSkewFactor())).append(",")
                    .append(String.format("%.2f", metric.getRightSkewFactor())).append(",")
                    .append(String.format("%.2f", metric.getMaxSkewFactor())).append(",")
                    .append(String.valueOf(metric.isSkewDetected())).append(",")
                    .append(String.format("%.2f", metric.getSkewPenaltyApplied())).append(",")
                    .append(String.valueOf(metric.isSkewAwarenessEnabled())).append("\n");

        } catch (IOException e) {
            System.err.println("Failed to write metrics to CSV: " + e.getMessage());
        }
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

    private double getMinCost(MetricEntry metric) {
        return Math.min(
                Math.min(metric.getBroadcastCost(), metric.getShuffleHashCost()),
                metric.getShuffleSortCost()
        );
    }

    private void ensureDirectory() {
        File dir = new File("results");
        if (!dir.exists()) {
            boolean created = dir.mkdirs();
            if (created) {
                System.out.println("Created results directory");
            }
        }
    }
}