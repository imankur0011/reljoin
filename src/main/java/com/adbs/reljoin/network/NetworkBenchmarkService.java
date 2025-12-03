package com.adbs.reljoin.network;

import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Statement;
import java.sql.ResultSet;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Service
public class NetworkBenchmarkService {

    @Autowired
    @Qualifier("ordersDataSource")
    private DataSource node1;

    @Autowired
    @Qualifier("inventoryDataSource")
    private DataSource node2;

    @Autowired
    @Qualifier("transactionsDataSource")
    private DataSource node3;

    @Autowired
    @Qualifier("deliveryDataSource")
    private DataSource node4;

    private final ExecutorService executor = Executors.newFixedThreadPool(4);
    private final Map<String, Double> networkLatency = new ConcurrentHashMap<>();
    private final Map<String, Double> networkBandwidth = new ConcurrentHashMap<>();

    public void runComprehensiveBenchmark() {
        System.out.println("Deriving network weight from benchmark...");
        System.out.println("Starting comprehensive network benchmark...");

        // First, test basic connectivity
        testNodeConnectivity();

        // Use enhanced measurement approach
        measureEnhancedNetworkMetrics();

        System.out.println("Network benchmark completed");
    }


    private void testNodeConnectivity() {
        System.out.println("Testing node connectivity...");
        for (int i = 1; i <= 4; i++) {
            boolean accessible = isNodeAccessible(i);
            System.out.printf("Node %d: %s%n", i, accessible ? "Accessible" : "Not accessible");
        }
    }

    private void measureEnhancedNetworkMetrics() {
        List<CompletableFuture<Void>> futures = new ArrayList<>();

        // Measure latency first
        for (int fromNode = 1; fromNode <= 4; fromNode++) {
            for (int toNode = 1; toNode <= 4; toNode++) {
                if (fromNode != toNode) {
                    final int from = fromNode;
                    final int to = toNode;

                    futures.add(CompletableFuture.runAsync(() -> {
                        try {
                            double latency = measureEnhancedLatency(from, to);
                            String key = from + "-" + to;
                            networkLatency.put(key, latency);
                            System.out.printf("Latency node %d -> %d: %.2f ms%n", from, to, latency);
                        } catch (Exception e) {
                            System.err.printf("Failed to measure latency %d->%d: %s%n", from, to, e.getMessage());
                            networkLatency.put(from + "-" + to, estimateLatency(from, to));
                        }
                    }, executor));
                }
            }
        }

        // Wait for latency measurements to complete
        try {
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]))
                    .orTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                    .join();
        } catch (Exception e) {
            System.err.println("Some latency measurements timed out");
        }

        // Clear futures for bandwidth measurements
        futures.clear();

        // Measure bandwidth
        for (int fromNode = 1; fromNode <= 4; fromNode++) {
            for (int toNode = 1; toNode <= 4; toNode++) {
                if (fromNode != toNode) {
                    final int from = fromNode;
                    final int to = toNode;

                    futures.add(CompletableFuture.runAsync(() -> {
                        try {
                            double bandwidth = measureEnhancedBandwidth(from, to);
                            String key = from + "-" + to;
                            networkBandwidth.put(key, bandwidth);
                            System.out.printf("Bandwidth node %d -> %d: %.2f MB/s%n", from, to, bandwidth);
                        } catch (Exception e) {
                            System.err.printf("Failed to measure bandwidth %d->%d: %s%n", from, to, e.getMessage());
                            networkBandwidth.put(from + "-" + to, estimateBandwidth(from, to));
                        }
                    }, executor));
                }
            }
        }

        try {
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]))
                    .orTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
                    .join();
        } catch (Exception e) {
            System.err.println("Some bandwidth measurements timed out");
        }
    }

    private double measureEnhancedLatency(int fromNode, int toNode) {
        List<Double> latencies = new ArrayList<>(); // Use Double for fractional milliseconds

        try {
            // Warm up connections
            testConnectionWithQuery(fromNode);
            testConnectionWithQuery(toNode);

            // Measure multiple times for accuracy
            for (int i = 0; i < 5; i++) {
                long startTime = System.nanoTime();

                // Simulate network round-trip by querying both nodes
                executeComplexQuery(fromNode);
                executeComplexQuery(toNode);

                long endTime = System.nanoTime();

                // Convert to milliseconds with decimal precision
                double durationMs = (endTime - startTime) / 1_000_000.0;
                latencies.add(durationMs);

                // Small delay between measurements
                try {
                    Thread.sleep(10);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }

            return calculateAverage(latencies);

        } catch (Exception e) {
            throw new RuntimeException("Enhanced latency measurement failed", e);
        }
    }

    private void executeComplexQuery(int node) {
        try (Connection conn = getDataSource(node).getConnection();
             Statement stmt = conn.createStatement()) {

            // Use a query that takes some time to execute
            String query = """
                SELECT 
                    table_schema,
                    table_name,
                    column_name,
                    data_type
                FROM information_schema.columns 
                WHERE table_schema = current_schema()
                LIMIT 10
                """;

            try (ResultSet rs = stmt.executeQuery(query)) {
                // Consume the results to ensure query execution
                int count = 0;
                while (rs.next() && count < 10) {
                    count++;
                }
            }

        } catch (Exception e) {
            throw new RuntimeException("Failed to execute complex query on node " + node, e);
        }
    }

    private double measureEnhancedBandwidth(int fromNode, int toNode) {
        try {
            // Warm up
            testConnectionWithQuery(fromNode);
            testConnectionWithQuery(toNode);

            long startTime = System.nanoTime();

            // Execute more operations for better measurement
            int operations = 100;
            for (int i = 0; i < operations; i++) {
                // Use more complex queries to simulate data transfer
                executeComplexQuery(fromNode);
                executeComplexQuery(toNode);

                // Additional operations to increase measurement duration
                if (i % 10 == 0) {
                    executeMultipleQueries(fromNode, 3);
                    executeMultipleQueries(toNode, 3);
                }
            }

            long endTime = System.nanoTime();

            // Calculate duration in seconds with precision
            double totalDurationSeconds = (endTime - startTime) / 1_000_000_000.0;

            if (totalDurationSeconds < 0.001) totalDurationSeconds = 0.001; // Minimum 1ms

            // Estimate data transferred (heuristic - adjust based on your needs)
            // Each complex query might transfer ~1KB of metadata
            double estimatedDataMB = operations * 0.002; // 2KB per operation
            double bandwidth = estimatedDataMB / totalDurationSeconds;

            return Math.min(bandwidth, 500.0); // Cap at 500 MB/s

        } catch (Exception e) {
            throw new RuntimeException("Enhanced bandwidth measurement failed", e);
        }
    }

    private void executeMultipleQueries(int node, int count) {
        try (Connection conn = getDataSource(node).getConnection();
             Statement stmt = conn.createStatement()) {

            for (int i = 0; i < count; i++) {
                try (ResultSet rs = stmt.executeQuery("SELECT 1")) {
                    // Consume result
                    if (rs.next()) {
                        rs.getInt(1);
                    }
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to execute queries on node " + node, e);
        }
    }

    private void testConnectionWithQuery(int node) {
        try (Connection conn = getDataSource(node).getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT 1")) {
            // Connection successful
            if (rs.next()) {
                rs.getInt(1); // Consume the result
            }
        } catch (Exception e) {
            throw new RuntimeException("Node " + node + " connection test failed", e);
        }
    }

    private boolean isNodeAccessible(int node) {
        try (Connection conn = getDataSource(node).getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT 1")) {
            return rs.next(); // Ensure we get a result
        } catch (Exception e) {
            System.err.printf("Node %d is not accessible: %s%n", node, e.getMessage());
            return false;
        }
    }

    private double calculateAverage(List<Double> values) {
        if (values.isEmpty()) return 0.0;

        double sum = 0.0;
        for (double value : values) {
            sum += value;
        }
        return sum / values.size();
    }


    private double estimateLatency(int fromNode, int toNode) {
        if (fromNode == toNode) return 0.1;

        double baseLatency = 0.5; // Base localhost latency
        double variation = Math.abs(fromNode - toNode) * 0.2; // Small variation

        return baseLatency + variation;
    }

    private double estimateBandwidth(int fromNode, int toNode) {
        if (fromNode == toNode) return 1000.0;

        return 100.0 + (Math.random() * 50.0); // 100-150 MB/s
    }

    public double calculateNetworkWeight() {
        // Calculate averages from available measurements
        double avgLatency = networkLatency.values().stream()
                .mapToDouble(Double::doubleValue)
                .average()
                .orElse(1.0);

        double avgBandwidth = networkBandwidth.values().stream()
                .mapToDouble(Double::doubleValue)
                .average()
                .orElse(100.0);

        double networkWeight = calculateRealisticWeight(avgLatency, avgBandwidth);

        System.out.printf("Network Metrics - Latency: %.3fms, Bandwidth: %.2f MB/s, Weight: %.2f%n",
                avgLatency, avgBandwidth, networkWeight);

        return networkWeight;
    }

    private double calculateRealisticWeight(double latency, double bandwidth) {

        double normalizedLatency = Math.min(latency / 2.0, 2.0);

        double normalizedBandwidth = Math.max(0.1, 2.0 - (bandwidth / 500.0));

        double weight = (normalizedLatency * 0.4) + (normalizedBandwidth * 0.6);

        return Math.max(0.1, Math.min(3.0, weight));
    }

    public Map<String, Object> getNetworkMetrics() {
        Map<String, Object> metrics = new LinkedHashMap<>();

        metrics.put("latency", new HashMap<>(networkLatency));
        metrics.put("bandwidth", new HashMap<>(networkBandwidth));
        metrics.put("averageLatency", networkLatency.values().stream()
                .mapToDouble(Double::doubleValue).average().orElse(0.0));
        metrics.put("averageBandwidth", networkBandwidth.values().stream()
                .mapToDouble(Double::doubleValue).average().orElse(0.0));
        metrics.put("derivedWeight", calculateNetworkWeight());
        metrics.put("lastUpdated", new Date());
        metrics.put("nodeHealth", getNodeHealthStatus());
        metrics.put("measurementMethod", "Enhanced timing with complex queries");
        metrics.put("environment", "localhost");

        return metrics;
    }

    private Map<Integer, Boolean> getNodeHealthStatus() {
        Map<Integer, Boolean> health = new HashMap<>();
        for (int i = 1; i <= 4; i++) {
            health.put(i, isNodeAccessible(i));
        }
        return health;
    }

    // Helper methods for database operations
    private DataSource getDataSource(int node) {
        return switch (node) {
            case 1 -> node1;
            case 2 -> node2;
            case 3 -> node3;
            case 4 -> node4;
            default -> throw new IllegalArgumentException("Invalid node: " + node);
        };
    }
}