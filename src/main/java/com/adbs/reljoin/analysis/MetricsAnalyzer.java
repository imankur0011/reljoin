package com.adbs.reljoin.analysis;

import com.adbs.reljoin.metrics.MetricEntry;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

@Component
public class MetricsAnalyzer {

    public Map<String, Object> analyzeMetrics(List<MetricEntry> metrics) {
        Map<String, Object> analysisResult = new LinkedHashMap<>();

        if (metrics == null || metrics.isEmpty()) {
            analysisResult.put("status", "NO_DATA");
            analysisResult.put("message", "No metrics available for analysis");
            return analysisResult;
        }

        // Filter out null metrics
        List<MetricEntry> validMetrics = metrics.stream()
                .filter(Objects::nonNull)
                .collect(Collectors.toList());

        if (validMetrics.isEmpty()) {
            analysisResult.put("status", "NO_VALID_DATA");
            analysisResult.put("message", "No valid metrics available for analysis");
            return analysisResult;
        }

        analysisResult.put("status", "ANALYSIS_COMPLETED");
        analysisResult.put("totalMetrics", validMetrics.size());
        analysisResult.put("summary", generateSummary(validMetrics));
        analysisResult.put("strategyPerformance", generateStrategyPerformance(validMetrics));
        analysisResult.put("selectionAccuracy", generateSelectionAccuracy(validMetrics));
        analysisResult.put("sizeCharacteristics", generateSizeCharacteristics(validMetrics));
        analysisResult.put("performanceComparison", generatePerformanceComparison(validMetrics));
        analysisResult.put("costEffectiveness", generateCostEffectiveness(validMetrics));
        analysisResult.put("skewAwareness", generateSkewAwarenessAnalysis(validMetrics));

        return analysisResult;
    }

    private Map<String, Object> generateSummary(List<MetricEntry> metrics) {
        long successfulExperiments = metrics.stream().filter(m -> m.getResultSize() > 0).count();
        double avgRelativeSize = metrics.stream()
                .filter(m -> m.getLeftSizeBytes() > 0 && m.getRightSizeBytes() > 0)
                .mapToDouble(m -> (double) Math.max(m.getLeftSizeBytes(), m.getRightSizeBytes())
                        / Math.min(m.getLeftSizeBytes(), m.getRightSizeBytes()))
                .average()
                .orElse(0.0);

        Map<String, Object> summary = new HashMap<>();
        summary.put("totalExperiments", metrics.size());
        summary.put("successfulExperiments", successfulExperiments);
        summary.put("failedExperiments", metrics.size() - successfulExperiments);
        summary.put("averageRelativeSize", String.format("%.2f", avgRelativeSize));
        summary.put("totalRowsProcessed", metrics.stream().mapToLong(MetricEntry::getResultSize).sum());
        return summary;
    }

    private List<Map<String, Object>> generateStrategyPerformance(List<MetricEntry> metrics) {
        var byStrategy = metrics.stream()
                .filter(m -> m.getStrategy() != null)
                .collect(Collectors.groupingBy(MetricEntry::getStrategy));

        return byStrategy.entrySet().stream()
                .map(entry -> {
                    List<MetricEntry> strategyMetrics = entry.getValue();
                    double avgTime = strategyMetrics.stream()
                            .mapToDouble(MetricEntry::getElapsedMs)
                            .average()
                            .orElse(0.0);

                    long totalRows = strategyMetrics.stream()
                            .mapToLong(MetricEntry::getResultSize)
                            .sum();

                    int successfulJoins = (int) strategyMetrics.stream()
                            .filter(m -> m.getResultSize() > 0)
                            .count();

                    Map<String, Object> performance = new HashMap<>();
                    performance.put("strategy", entry.getKey());
                    performance.put("averageTimeMs", String.format("%.2f", avgTime));
                    performance.put("successRate", String.format("%.1f%%", (double) successfulJoins / strategyMetrics.size() * 100));
                    performance.put("totalRows", totalRows);
                    performance.put("experimentCount", strategyMetrics.size());
                    return performance;
                })
                .collect(Collectors.toList());
    }

    private Map<String, Object> generateSelectionAccuracy(List<MetricEntry> metrics) {
        int optimalSelections = 0;
        List<Map<String, Object>> suboptimalSelections = new ArrayList<>();

        for (MetricEntry metric : metrics) {
            if (metric.getResultSize() == 0) continue;
            if (metric.getStrategy() == null) continue;

            Map<String, Double> strategyCosts = Map.of(
                    "BROADCAST_HASH", metric.getBroadcastCost(),
                    "SHUFFLE_HASH", metric.getShuffleHashCost(),
                    "SHUFFLE_SORT", metric.getShuffleSortCost()
            );

            String bestStrategy = strategyCosts.entrySet().stream()
                    .min(Map.Entry.comparingByValue())
                    .map(Map.Entry::getKey)
                    .orElse("UNKNOWN");

            boolean isOptimal = metric.getStrategy().equals(bestStrategy);

            if (isOptimal) {
                optimalSelections++;
            } else {
                double costDiff = strategyCosts.get(metric.getStrategy()) - strategyCosts.get(bestStrategy);
                Map<String, Object> suboptimal = new HashMap<>();
                suboptimal.put("leftTable", shortenTableName(metric.getLeftTable()));
                suboptimal.put("rightTable", shortenTableName(metric.getRightTable()));
                suboptimal.put("selectedStrategy", metric.getStrategy());
                suboptimal.put("optimalStrategy", bestStrategy);
                suboptimal.put("costDifference", String.format("%.0f", costDiff));
                suboptimalSelections.add(suboptimal);
            }
        }

        double accuracy = metrics.isEmpty() ? 0 : (double) optimalSelections / metrics.size() * 100;

        Map<String, Object> accuracyResult = new HashMap<>();
        accuracyResult.put("accuracyRate", String.format("%.1f%%", accuracy));
        accuracyResult.put("optimalSelections", optimalSelections);
        accuracyResult.put("totalSelections", metrics.size());
        accuracyResult.put("suboptimalSelections", suboptimalSelections);
        return accuracyResult;
    }

    private List<Map<String, Object>> generateSizeCharacteristics(List<MetricEntry> metrics) {
        Map<String, List<MetricEntry>> byRelativeSize = metrics.stream()
                .filter(m -> m.getLeftSizeBytes() > 0 && m.getRightSizeBytes() > 0)
                .collect(Collectors.groupingBy(metric -> {
                    double relativeSize = (double) Math.max(metric.getLeftSizeBytes(), metric.getRightSizeBytes())
                            / Math.min(metric.getLeftSizeBytes(), metric.getRightSizeBytes());
                    if (relativeSize < 2.0) return "1.0-2.0 (similar)";
                    else if (relativeSize < 5.0) return "2.0-5.0 (moderate)";
                    else return "5.0+ (different)";
                }));

        return byRelativeSize.entrySet().stream()
                .map(entry -> {
                    String mostUsedStrategy = entry.getValue().stream()
                            .filter(m -> m.getStrategy() != null)
                            .collect(Collectors.groupingBy(MetricEntry::getStrategy, Collectors.counting()))
                            .entrySet().stream()
                            .max(Map.Entry.comparingByValue())
                            .map(Map.Entry::getKey)
                            .orElse("UNKNOWN");

                    Map<String, Object> sizeChar = new HashMap<>();
                    sizeChar.put("sizeRange", entry.getKey());
                    sizeChar.put("mostUsedStrategy", mostUsedStrategy);
                    sizeChar.put("experimentCount", entry.getValue().size());
                    return sizeChar;
                })
                .collect(Collectors.toList());
    }

    private Map<String, Object> generatePerformanceComparison(List<MetricEntry> metrics) {
        var sameNode = metrics.stream()
                .filter(m -> m.getLeftTable() != null && m.getRightTable() != null)
                .filter(m -> m.getLeftTable().contains("orders_node") && m.getRightTable().contains("orders_node"))
                .collect(Collectors.toList());

        var crossNode = metrics.stream()
                .filter(m -> m.getLeftTable() != null && m.getRightTable() != null)
                .filter(m -> !(m.getLeftTable().contains("orders_node") && m.getRightTable().contains("orders_node")))
                .collect(Collectors.toList());

        double avgSameNodeTime = sameNode.stream()
                .mapToDouble(MetricEntry::getElapsedMs)
                .average()
                .orElse(0.0);

        double avgCrossNodeTime = crossNode.stream()
                .mapToDouble(MetricEntry::getElapsedMs)
                .average()
                .orElse(0.0);

        double overhead = avgSameNodeTime > 0 ? avgCrossNodeTime / avgSameNodeTime : 0;

        Map<String, Object> sameNodeMap = new HashMap<>();
        sameNodeMap.put("averageTimeMs", String.format("%.2f", avgSameNodeTime));
        sameNodeMap.put("experimentCount", sameNode.size());

        Map<String, Object> crossNodeMap = new HashMap<>();
        crossNodeMap.put("averageTimeMs", String.format("%.2f", avgCrossNodeTime));
        crossNodeMap.put("experimentCount", crossNode.size());

        Map<String, Object> performance = new HashMap<>();
        performance.put("sameNode", sameNodeMap);
        performance.put("crossNode", crossNodeMap);
        performance.put("overhead", String.format("%.1fx", overhead));
        return performance;
    }

    private List<Map<String, Object>> generateCostEffectiveness(List<MetricEntry> metrics) {
        System.out.println("DEBUG: Processing " + metrics.size() + " metrics for cost effectiveness");
        metrics.stream().limit(3).forEach(metric -> {
            System.out.println("DEBUG Metric:");
            System.out.println("  - Tables: " + metric.getLeftTable() + " ⋈ " + metric.getRightTable());
            System.out.println("  - Strategy: " + metric.getStrategy());
            System.out.println("  - Broadcast Cost: " + metric.getBroadcastCost());
            System.out.println("  - ShuffleHash Cost: " + metric.getShuffleHashCost());
            System.out.println("  - ShuffleSort Cost: " + metric.getShuffleSortCost());
            System.out.println("  - Selected Cost: " + getSelectedCost(metric));
        });

        return metrics.stream()
                .filter(m -> m.getLeftTable() != null && m.getRightTable() != null)
                .map(metric -> {
                    double relativeSize = (double) Math.max(metric.getLeftSizeBytes(), metric.getRightSizeBytes())
                            / Math.min(metric.getLeftSizeBytes(), metric.getRightSizeBytes());

                    double selectedCost = getSelectedCost(metric);
                    double minCost = getMinCost(metric);
                    double costSavings = minCost > 0 ? (minCost / selectedCost - 1) * 100 : 0;

                    Map<String, Object> costEffect = new HashMap<>();
                    costEffect.put("leftTable", shortenTableName(metric.getLeftTable()));
                    costEffect.put("rightTable", shortenTableName(metric.getRightTable()));
                    costEffect.put("relativeSize", String.format("%.2f", relativeSize));
                    costEffect.put("strategy", metric.getStrategy());
                    costEffect.put("executionTimeMs", String.format("%.2f", metric.getElapsedMs()));
                    costEffect.put("costSavings", String.format("%+.1f%%", costSavings));

                    costEffect.put("broadcastCost", metric.getBroadcastCost());
                    costEffect.put("shuffleHashCost", metric.getShuffleHashCost());
                    costEffect.put("shuffleSortCost", metric.getShuffleSortCost());
                    costEffect.put("selectedCost", selectedCost);

                    return costEffect;
                })
                .collect(Collectors.toList());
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

    private String shortenTableName(String tableName) {
        if (tableName == null) return "null";
        return tableName.replace("orders_node.", "o.")
                .replace("inventory_node.", "i.")
                .replace("transactions_node.", "t.")
                .replace("delivery_node.", "d.")
                .replace("customers", "cust")
                .replace("order_items", "items")
                .replace("transaction_info", "txn")
                .replace("inventory", "inv")
                .replace("shipments", "ship");
    }

    private Map<String, Object> generateSkewAwarenessAnalysis(List<MetricEntry> metrics) {
        long totalWithSkewAwareness = metrics.stream()
                .filter(MetricEntry::isSkewAwarenessEnabled)
                .count();

        long skewDetectedCases = metrics.stream()
                .filter(MetricEntry::isSkewDetected)
                .count();

        double avgSkewFactor = metrics.stream()
                .mapToDouble(MetricEntry::getMaxSkewFactor)
                .average()
                .orElse(1.0);

        double avgSkewPenalty = metrics.stream()
                .mapToDouble(MetricEntry::getSkewPenaltyApplied)
                .average()
                .orElse(0.0);

        // Analyze strategy changes due to skew
        List<Map<String, Object>> skewImpactCases = new ArrayList<>();
        for (MetricEntry metric : metrics) {
            if (metric.isSkewDetected() && metric.getSkewPenaltyApplied() > 0) {
                Map<String, Object> impact = new HashMap<>();
                impact.put("tables", shortenTableName(metric.getLeftTable()) + " ⋈ " + shortenTableName(metric.getRightTable()));
                impact.put("skewFactor", String.format("%.2f", metric.getMaxSkewFactor()));
                impact.put("strategy", metric.getStrategy());
                impact.put("skewPenalty", String.format("%.2f", metric.getSkewPenaltyApplied()));
                impact.put("executionTime", String.format("%.2f ms", metric.getElapsedMs()));
                skewImpactCases.add(impact);
            }
        }
        Map<String, Object> skewAnalysis = new HashMap<>();
        skewAnalysis.put("skewAwarenessEnabled", totalWithSkewAwareness > 0);
        skewAnalysis.put("totalSkewAwareExperiments", totalWithSkewAwareness);
        skewAnalysis.put("skewDetectedCases", skewDetectedCases);
        skewAnalysis.put("skewDetectionRate",
                totalWithSkewAwareness > 0 ?
                        String.format("%.1f%%", (double) skewDetectedCases / totalWithSkewAwareness * 100) : "0%");
        skewAnalysis.put("averageSkewFactor", String.format("%.2f", avgSkewFactor));
        skewAnalysis.put("averageSkewPenalty", String.format("%.2f", avgSkewPenalty));
        skewAnalysis.put("skewImpactCases", skewImpactCases);

        return skewAnalysis;
    }
}