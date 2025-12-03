package com.adbs.reljoin.cost;

import com.adbs.reljoin.network.NetworkBenchmarkService;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;


@Component
public class DynamicCostModel {

    @Autowired
    private NetworkBenchmarkService networkBenchmarkService;
    private final SkewAwareJoinOptimizer skewAwareJoinOptimizer;

    @Value("${reljoin.cost.partitions:4}")
    private int partitions;

    private double networkWeight;
    private boolean autoNetworkWeight = true;
    private boolean enableSkewAwareness = true;

    public DynamicCostModel(NetworkBenchmarkService networkBenchmarkService,
                            SkewAwareJoinOptimizer skewAwareJoinOptimizer) {
        this.networkBenchmarkService = networkBenchmarkService;
        this.skewAwareJoinOptimizer = skewAwareJoinOptimizer;
    }


    @PostConstruct
    public void initialize() {
        if (autoNetworkWeight) {
            deriveNetworkWeightFromBenchmark();
        } else {
            this.networkWeight = 1.0;
        }
    }

    public void deriveNetworkWeightFromBenchmark() {
        System.out.println("Deriving network weight from benchmark...");
        networkBenchmarkService.runComprehensiveBenchmark();
        this.networkWeight = networkBenchmarkService.calculateNetworkWeight();
        System.out.printf("Derived network weight: %.2f%n", this.networkWeight);
    }

    public double broadcastCost(long sizeA, long sizeB) {
        long larger = Math.max(sizeA, sizeB);
        long smaller = Math.min(sizeA, sizeB);

        double factor = (networkWeight * partitions - networkWeight + partitions + 1);
        return larger + factor * smaller;
    }

    public double shuffleHashCost(long sizeA, long sizeB) {
        double coeffA = (networkWeight * partitions - networkWeight + partitions) / (double) partitions;
        double coeffB = (networkWeight * partitions - networkWeight + 2 * partitions) / (double) partitions;
        return coeffA * sizeA + coeffB * sizeB;
    }

    public double shuffleSortCost(long sizeA, long sizeB, long cardinalityA, long cardinalityB) {
        double baseCoeff = (networkWeight * partitions - networkWeight + partitions) / (double) partitions;

        double logA = Math.log(cardinalityA / (double) partitions) / Math.log(2);
        double logB = Math.log(cardinalityB / (double) partitions) / Math.log(2);

        double coeffA = baseCoeff + logA;
        double coeffB = baseCoeff + logB;

        return coeffA * sizeA + coeffB * sizeB;
    }

    public double getBroadcastThreshold() {
        return (partitions * networkWeight + partitions - networkWeight) / networkWeight;
    }

    // Getters and setters
    public int getPartitions() {
        return partitions;
    }

    public void setPartitions(int partitions) {
        this.partitions = partitions;
    }

    public double getNetworkWeight() {
        return networkWeight;
    }

    public void setNetworkWeight(double networkWeight) {
        this.networkWeight = networkWeight;
        this.autoNetworkWeight = false; // Manual override
    }

    public void enableAutoNetworkWeight() {
        this.autoNetworkWeight = true;
        deriveNetworkWeightFromBenchmark();
    }

    public boolean isAutoNetworkWeight() {
        return autoNetworkWeight;
    }

    public double getCalculatedBroadcastThreshold() {
        return getBroadcastThreshold();
    }

    public String chooseStrategy(String leftTable, String rightTable,
                                 String leftKey, String rightKey,
                                 int leftNode, int rightNode,
                                 long sizeA, long sizeB,
                                 long cardinalityA, long cardinalityB) {

        if (sizeA == 0 || sizeB == 0) {
            return "BROADCAST"; // Fallback
        }

        double relativeSize = (double) Math.max(sizeA, sizeB) / Math.min(sizeA, sizeB);
        double threshold = getBroadcastThreshold();

        // Calculate all base costs first
        double broadcastCost = broadcastCost(sizeA, sizeB);
        double shuffleHashCost = shuffleHashCost(sizeA, sizeB);
        double shuffleSortCost = shuffleSortCost(sizeA, sizeB, cardinalityA, cardinalityB);

        if (enableSkewAwareness) {
            broadcastCost = skewAwareJoinOptimizer.calculateSkewAdjustedCost(
                    "BROADCAST", broadcastCost, leftTable, rightTable, leftKey, rightKey, leftNode, rightNode);


            shuffleHashCost = skewAwareJoinOptimizer.calculateSkewAdjustedCost(
                    "SHUFFLE_HASH", shuffleHashCost, leftTable, rightTable, leftKey, rightKey, leftNode, rightNode);

            shuffleSortCost = skewAwareJoinOptimizer.calculateSkewAdjustedCost(
                    "SHUFFLE_SORT", shuffleSortCost, leftTable, rightTable, leftKey, rightKey, leftNode, rightNode);
        }

        if (broadcastCost <= shuffleHashCost && broadcastCost <= shuffleSortCost) {
            return "BROADCAST";
        } else if (shuffleHashCost <= shuffleSortCost) {
            return "SHUFFLE_HASH";
        } else {
            return "SHUFFLE_SORT";
        }
}

    public double calculateBaseCost(String strategy, long sizeA, long sizeB) {
        return calculateBaseCost(strategy, sizeA, sizeB, 0L, 0L);
    }

    public double calculateBaseCost(String strategy, long sizeA, long sizeB, long cardinalityA, long cardinalityB) {
        switch (strategy.toUpperCase()) {
            case "BROADCAST":
            case "BROADCAST_HASH":
                return broadcastCost(sizeA, sizeB);

            case "SHUFFLE_HASH":
                return shuffleHashCost(sizeA, sizeB);

            case "SHUFFLE_SORT":
                // Use provided cardinality or estimate if not available
                long cardA = cardinalityA > 0 ? cardinalityA : Math.max(sizeA / 100, 1);
                long cardB = cardinalityB > 0 ? cardinalityB : Math.max(sizeB / 100, 1);
                return shuffleSortCost(sizeA, sizeB, cardA, cardB);

            default:
                return (sizeA + sizeB) / 1024.0; // Normalized cost
        }
    }

    // Utility method to get all base costs
    public Map<String, Double> calculateAllBaseCosts(long sizeA, long sizeB, long cardinalityA, long cardinalityB) {
        Map<String, Double> costs = new HashMap<>();
        costs.put("BROADCAST_HASH", broadcastCost(sizeA, sizeB));
        costs.put("SHUFFLE_HASH", shuffleHashCost(sizeA, sizeB));
        costs.put("SHUFFLE_SORT", shuffleSortCost(sizeA, sizeB, cardinalityA, cardinalityB));
        return costs;
    }

    public boolean isSkewAwarenessEnabled() {
        return enableSkewAwareness;
    }

    public void setSkewAwarenessEnabled(boolean enableSkewAwareness) {
        this.enableSkewAwareness = enableSkewAwareness;
        System.out.printf("Skew awareness %s%n", enableSkewAwareness ? "ENABLED" : "DISABLED");
    }
}