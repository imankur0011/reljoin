package com.adbs.reljoin.controller;

import com.adbs.reljoin.metrics.MetricEntry;
import com.adbs.reljoin.service.ExperimentRunner;
import com.adbs.reljoin.strategy.JoinStrategy;
import com.adbs.reljoin.strategy.RelJoinSelector;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/experiment")
public class ExperimentController {

    @Autowired
    private ExperimentRunner experimentRunner;

    @Autowired
    private RelJoinSelector strategySelector;

    @GetMapping("/run")
    public ResponseEntity<Object> runSingleExperiment(
            @RequestParam String leftTable,
            @RequestParam String rightTable,
            @RequestParam(required = false) String strategy) {

        try {
            if (strategy != null && !strategy.equals("AUTO")) {
                // Force specific strategy - use the experiment runner to ensure proper metric collection
                MetricEntry result = experimentRunner.runForcedStrategy(leftTable, rightTable, strategy);
                return ResponseEntity.ok(Map.of(
                        "type", "FORCED_STRATEGY",
                        "strategy", strategy,
                        "leftTable", leftTable,
                        "rightTable", rightTable,
                        "result", result
                ));
            } else {
                // Use RelJoin auto-selection
                MetricEntry result = experimentRunner.runExperiment(leftTable, rightTable);
                return ResponseEntity.ok(Map.of(
                        "type", "AUTO_SELECTION",
                        "leftTable", leftTable,
                        "rightTable", rightTable,
                        "result", result
                ));
            }
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "Experiment failed",
                    "message", e.getMessage(),
                    "leftTable", leftTable,
                    "rightTable", rightTable
            ));
        }
    }

    private MetricEntry executeForcedStrategy(String strategy, String leftTable, String rightTable) {
        // Extract node and key information from the tables
        Map<String, Integer> tableToNode = Map.of(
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

        Map<String, String> tableToJoinKey = Map.of(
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

        int leftNode = tableToNode.get(leftTable);
        int rightNode = tableToNode.get(rightTable);
        String leftKey = tableToJoinKey.get(leftTable);
        String rightKey = tableToJoinKey.get(rightTable);

        // Get the forced strategy and execute it
        JoinStrategy forcedStrategy = strategySelector.forceStrategy(strategy);
        long result = forcedStrategy.executeJoin(leftTable, rightTable, leftKey, rightKey, leftNode, rightNode);

        // The strategy should have created a MetricEntry in GlobalMetricsCollector
        // If not, create a basic one
        return createBasicMetricEntry(leftTable, rightTable, result, strategy);
    }

    private MetricEntry createBasicMetricEntry(String leftTable, String rightTable, long resultSize, String strategy) {
        MetricEntry metric = new MetricEntry();
        metric.setStrategy(strategy);
        metric.setLeftTable(leftTable);
        metric.setRightTable(rightTable);
        metric.setResultSize((int) resultSize);
        metric.computeElapsed();
        return metric;
    }

    @GetMapping("/runAll")
    public ResponseEntity<Object> runAllExperiments() {
        try {
            List<MetricEntry> results = experimentRunner.runAllExperiments();
            return ResponseEntity.ok(Map.of(
                    "type", "BATCH_EXPERIMENTS",
                    "totalExperiments", results.size(),
                    "results", results,
                    "summary", Map.of(
                            "successful", results.stream().filter(m -> m.getResultSize() > 0).count(),
                            "failed", results.stream().filter(m -> m.getResultSize() == 0).count()
                    )
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "Batch experiments failed",
                    "message", e.getMessage()
            ));
        }
    }

    @GetMapping("/compare")
    public ResponseEntity<Object> compareStrategies(@RequestParam String leftTable,
                                                    @RequestParam String rightTable) {
        try {
            List<String> strategies = List.of("BROADCAST", "SHUFFLE_HASH", "SHUFFLE_SORT");
            List<Map<String, Object>> comparisonResults = new ArrayList<>();

            for (String strategy : strategies) {
                System.out.printf("=== Running with forced strategy: %s ===%n", strategy);
                MetricEntry result = executeForcedStrategy(strategy, leftTable, rightTable);

                comparisonResults.add(Map.of(
                        "strategy", strategy,
                        "result", result
                ));
            }

            return ResponseEntity.ok(Map.of(
                    "type", "STRATEGY_COMPARISON",
                    "leftTable", leftTable,
                    "rightTable", rightTable,
                    "comparisons", comparisonResults
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "Strategy comparison failed",
                    "message", e.getMessage(),
                    "leftTable", leftTable,
                    "rightTable", rightTable
            ));
        }
    }

    @GetMapping("/tables")
    public ResponseEntity<Map<String, Object>> getAvailableTables() {
        return ResponseEntity.ok(Map.of(
                "tables", Map.of(
                        "orders_node.orders", "Node 1 - Orders table",
                        "orders_node.order_items", "Node 1 - Order items",
                        "orders_node.products", "Node 1 - Products",
                        "orders_node.customers", "Node 1 - Customers",
                        "inventory_node.inventory", "Node 2 - Inventory",
                        "inventory_node.warehouses", "Node 2 - Warehouses",
                        "transactions_node.transaction_info", "Node 3 - Transactions",
                        "delivery_node.shipments", "Node 4 - Shipments",
                        "delivery_node.routes", "Node 4 - Routes"
                ),
                "totalTables", 9
        ));
    }

    @GetMapping("/strategies")
    public ResponseEntity<Map<String, Object>> getAvailableStrategies() {
        return ResponseEntity.ok(Map.of(
                "strategies", Map.of(
                        "AUTO", "RelJoin auto-selection (cost-based)",
                        "BROADCAST", "Broadcast Hash Join",
                        "SHUFFLE_HASH", "Shuffle Hash Join",
                        "SHUFFLE_SORT", "Shuffle Sort Join"
                ),
                "defaultStrategy", "AUTO"
        ));
    }
}