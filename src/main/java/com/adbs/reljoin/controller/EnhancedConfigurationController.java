package com.adbs.reljoin.controller;

import com.adbs.reljoin.cost.DynamicCostModel;
import com.adbs.reljoin.network.NetworkBenchmarkService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/config")
public class EnhancedConfigurationController {

    @Autowired
    private DynamicCostModel costModel;

    @Autowired
    private NetworkBenchmarkService networkBenchmarkService;

    @GetMapping("/cost")
    public ResponseEntity<Map<String, Object>> getCostConfiguration() {
        return ResponseEntity.ok(Map.of(
                "partitions", costModel.getPartitions(),
                "networkWeight", costModel.getNetworkWeight(),
                "autoNetworkWeight", costModel.isAutoNetworkWeight(),
                "calculatedBroadcastThreshold", costModel.getCalculatedBroadcastThreshold(),
                "description", Map.of(
                        "partitions", "Number of partitions for shuffle operations (p)",
                        "networkWeight", "Relative weight of network cost vs computing cost (w)",
                        "autoNetworkWeight", "Whether network weight is automatically derived",
                        "broadcastThreshold", "Calculated threshold for broadcast vs shuffle (k₀)"
                )
        ));
    }

    @GetMapping("/network/metrics")
    public ResponseEntity<Map<String, Object>> getNetworkMetrics() {
        return ResponseEntity.ok(networkBenchmarkService.getNetworkMetrics());
    }

    @PostMapping("/network/benchmark")
    public ResponseEntity<Map<String, Object>> runNetworkBenchmark() {
        try {
            networkBenchmarkService.runComprehensiveBenchmark();
            costModel.deriveNetworkWeightFromBenchmark();

            return ResponseEntity.ok(Map.of(
                    "status", "success",
                    "message", "Network benchmark completed successfully",
                    "derivedNetworkWeight", costModel.getNetworkWeight(),
                    "metrics", networkBenchmarkService.getNetworkMetrics()
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "status", "error",
                    "message", "Network benchmark failed: " + e.getMessage()
            ));
        }
    }

    @PutMapping("/cost")
    public ResponseEntity<Map<String, Object>> updateCostConfiguration(
            @RequestParam(required = false) Integer partitions,
            @RequestParam(required = false) Double networkWeight,
            @RequestParam(required = false) Boolean autoNetworkWeight) {

        Map<String, Object> changes = new java.util.HashMap<>();

        if (partitions != null && partitions > 0) {
            int oldPartitions = costModel.getPartitions();
            costModel.setPartitions(partitions);
            changes.put("partitions", Map.of("old", oldPartitions, "new", partitions));
        }

        if (networkWeight != null && networkWeight >= 0) {
            double oldWeight = costModel.getNetworkWeight();
            costModel.setNetworkWeight(networkWeight);
            changes.put("networkWeight", Map.of("old", oldWeight, "new", networkWeight));
        }

        if (autoNetworkWeight != null) {
            if (autoNetworkWeight) {
                costModel.enableAutoNetworkWeight();
                changes.put("autoNetworkWeight", Map.of("old", false, "new", true));
            } else {
                changes.put("autoNetworkWeight", Map.of("old", true, "new", false));
            }
        }

        if (changes.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "No valid parameters provided"
            ));
        }

        changes.put("newBroadcastThreshold", costModel.getCalculatedBroadcastThreshold());
        changes.put("message", "Cost configuration updated successfully");

        return ResponseEntity.ok(changes);
    }

}