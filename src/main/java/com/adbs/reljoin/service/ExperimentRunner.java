package com.adbs.reljoin.service;

import com.adbs.reljoin.analysis.MetricsAnalyzer;
import com.adbs.reljoin.metrics.GlobalMetricsCollector;
import com.adbs.reljoin.metrics.MetricEntry;
import com.adbs.reljoin.strategy.JoinStrategy;
import com.adbs.reljoin.strategy.RelJoinSelector;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
public class ExperimentRunner {

    @Autowired
    private RelJoinSelector strategySelector;

    @Autowired
    private MetricsAnalyzer metricsAnalyzer;

    @Autowired
    private GlobalMetricsCollector globalMetricsCollector;

    private final Map<String, Integer> tableToNode = Map.of(
            "orders_node.orders", 1,
            "orders_node.order_items", 1,
            "orders_node.products", 1,
            "orders_node.customers", 1,
            "inventory_node.inventory", 2,
            "inventory_node.warehouses", 2,
            "transactions_node.transaction_info", 3,
            "delivery_node.shipments", 4,
            "delivery_node.routes", 4
    );

    private final Map<String, String> tableToJoinKey = Map.of(
            "orders_node.orders", "orderid",
            "orders_node.order_items", "order_id",
            "orders_node.products", "productid",
            "orders_node.customers", "customerid",
            "inventory_node.inventory", "productid",
            "inventory_node.warehouses", "warehouseid",
            "transactions_node.transaction_info", "customerid",
            "delivery_node.shipments", "orderid",
            "delivery_node.routes", "routeid"
    );

    public MetricEntry runExperiment(String leftTable, String rightTable) {
        int leftNode = tableToNode.get(leftTable);
        int rightNode = tableToNode.get(rightTable);

        String leftKey = tableToJoinKey.get(leftTable);
        String rightKey = tableToJoinKey.get(rightTable);

        System.out.printf("\n" + "=".repeat(80));
        System.out.printf("RUNNING EXPERIMENT: %s (node %d) ⋈ %s (node %d)%n",
                leftTable, leftNode, rightTable, rightNode);
        System.out.println("=".repeat(80));

        // Select best strategy using RelJoin cost model
        JoinStrategy strategy = strategySelector.selectBestStrategy(
                leftTable, rightTable, leftKey, rightKey, leftNode, rightNode);

        // Execute join - this will create and store the MetricEntry in GlobalMetricsCollector
        long result = strategy.executeJoin(leftTable, rightTable, leftKey, rightKey, leftNode, rightNode);

        System.out.printf("EXPERIMENT COMPLETE: %d rows%n%n", result);

        // Get the latest metric from the global collector
        List<MetricEntry> allMetrics = globalMetricsCollector.getAllMetrics();
        if (!allMetrics.isEmpty()) {
            // Return the most recent metric (the one just created by the strategy)
            MetricEntry latestMetric = allMetrics.get(allMetrics.size() - 1);

            // Verify it's for the current experiment
            if (latestMetric.getLeftTable() != null &&
                    latestMetric.getLeftTable().equals(leftTable) &&
                    latestMetric.getRightTable().equals(rightTable)) {
                return latestMetric;
            }
        }

        // Fallback: create a basic metric if none was found
        return createBasicMetricEntry(leftTable, rightTable, result, strategy.getName());
    }

    private MetricEntry createBasicMetricEntry(String leftTable, String rightTable, long resultSize, String strategy) {
        MetricEntry metric = new MetricEntry();
        metric.setStrategy(strategy);
        metric.setLeftTable(leftTable);
        metric.setRightTable(rightTable);
        metric.setResultSize((int) resultSize);
        metric.computeElapsed(); // This will set the end time
        return metric;
    }

    public List<MetricEntry> runAllExperiments() {

        System.out.println("STARTING COMPREHENSIVE EXPERIMENT SUITE");

        // Define comprehensive experiment scenarios
        String[][] experiments = {
                // Same node joins
                {"orders_node.orders", "orders_node.order_items"},
                {"orders_node.orders", "orders_node.customers"},
                {"orders_node.order_items", "orders_node.products"},

                // Cross node joins with different size characteristics
                {"orders_node.orders", "inventory_node.inventory"},
                {"orders_node.order_items", "inventory_node.inventory"},
                {"orders_node.products", "inventory_node.inventory"},
                {"inventory_node.inventory", "transactions_node.transaction_info"},
                {"orders_node.orders", "delivery_node.shipments"},
                {"orders_node.customers", "transactions_node.transaction_info"}
        };

        System.out.println("Total experiments: " + experiments.length);

        List<MetricEntry> results = new ArrayList<>();
        for (String[] experiment : experiments) {
            try {
                MetricEntry result = runExperiment(experiment[0], experiment[1]);
                results.add(result);
                // Small delay between experiments
                Thread.sleep(100);
            } catch (Exception e) {
                System.err.println("Experiment failed: " + e.getMessage());
                e.printStackTrace();
                // Create error metric
                MetricEntry errorMetric = createBasicMetricEntry(experiment[0], experiment[1], 0, "ERROR");
                results.add(errorMetric);
            }
        }

        // Analyze results
        metricsAnalyzer.analyzeMetrics(results);

        return results;
    }

    public void runStrategyComparison(String leftTable, String rightTable) {
        System.out.println("\n" + "=".repeat(80));
        System.out.println("STRATEGY COMPARISON: " + leftTable + " ⋈ " + rightTable);
        System.out.println("=".repeat(80));

        int leftNode = tableToNode.get(leftTable);
        int rightNode = tableToNode.get(rightTable);
        String leftKey = tableToJoinKey.get(leftTable);
        String rightKey = tableToJoinKey.get(rightTable);

        // Test all strategies
        String[] strategies = {"BROADCAST", "SHUFFLE_HASH", "SHUFFLE_SORT"};

        for (String strategyName : strategies) {
            try {
                System.out.printf("\n--- Testing %s strategy ---%n", strategyName);
                JoinStrategy strategy = strategySelector.forceStrategy(strategyName);
                long result = strategy.executeJoin(leftTable, rightTable, leftKey, rightKey, leftNode, rightNode);
                System.out.printf("%s result: %d rows%n", strategyName, result);
            } catch (Exception e) {
                System.err.println("Strategy " + strategyName + " failed: " + e.getMessage());
            }
        }
    }
    // Add this method to SimpleExperimentRunner class
    public MetricEntry runForcedStrategy(String leftTable, String rightTable, String strategy) {
        int leftNode = tableToNode.get(leftTable);
        int rightNode = tableToNode.get(rightTable);
        String leftKey = tableToJoinKey.get(leftTable);
        String rightKey = tableToJoinKey.get(rightTable);

        System.out.printf("\n" + "=".repeat(80));
        System.out.printf("RUNNING FORCED STRATEGY: %s (node %d) ⋈ %s (node %d) [%s]%n",
                leftTable, leftNode, rightTable, rightNode, strategy);
        System.out.println("=".repeat(80));

        // Get the forced strategy
        JoinStrategy forcedStrategy = strategySelector.forceStrategy(strategy);

        // Execute join - this will create and store the MetricEntry in GlobalMetricsCollector
        long result = forcedStrategy.executeJoin(leftTable, rightTable, leftKey, rightKey, leftNode, rightNode);

        System.out.printf("FORCED STRATEGY COMPLETE: %s -> %d rows%n%n", strategy, result);

        // Get the latest metric from the global collector
        List<MetricEntry> allMetrics = globalMetricsCollector.getAllMetrics();
        if (!allMetrics.isEmpty()) {
            // Return the most recent metric (the one just created by the strategy)
            MetricEntry latestMetric = allMetrics.get(allMetrics.size() - 1);

            // Verify it's for the current experiment
            if (latestMetric.getLeftTable() != null &&
                    latestMetric.getLeftTable().equals(leftTable) &&
                    latestMetric.getRightTable().equals(rightTable)) {
                return latestMetric;
            }
        }

        // Fallback: create a basic metric if none was found
        return createBasicMetricEntry(leftTable, rightTable, result, strategy);
    }
}