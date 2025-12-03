package com.adbs.reljoin.cost;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;

@Component
public class SkewAwareJoinOptimizer {

    private final DataSource node1;
    private final DataSource node2;
    private final DataSource node3;
    private final DataSource node4;

    private final Map<String, Double> skewCache = new HashMap<>();
    private static final double SKEW_THRESHOLD = 2.0;
    private static final double SKEW_PENALTY_FACTOR = 0.3;

    public SkewAwareJoinOptimizer(
            @Qualifier("ordersDataSource") DataSource node1,
            @Qualifier("inventoryDataSource") DataSource node2,
            @Qualifier("transactionsDataSource") DataSource node3,
            @Qualifier("deliveryDataSource") DataSource node4) {
        this.node1 = node1;
        this.node2 = node2;
        this.node3 = node3;
        this.node4 = node4;
    }

    public double calculateSkewAdjustedCost(String strategy, double baseCost,
                                            String leftTable, String rightTable,
                                            String leftJoinKey, String rightJoinKey,
                                            int leftNode, int rightNode) {

        // Detect skew for both tables
        double leftSkew = detectKeySkew(leftTable, leftJoinKey, leftNode);
        double rightSkew = detectKeySkew(rightTable, rightJoinKey, rightNode);
        double maxSkew = Math.max(leftSkew, rightSkew);

        System.out.printf("Skew Detection - %s: %.2f, %s: %.2f, Max: %.2f%n",
                leftTable, leftSkew, rightTable, rightSkew, maxSkew);

        // Apply skew penalty to strategies that suffer from skew
        if (maxSkew > SKEW_THRESHOLD) {
            double skewAdjustedCost = applySkewPenalty(strategy, baseCost, maxSkew);
            System.out.printf("Skew penalty applied: %s cost %.2f → %.2f (skew: %.2f)%n",
                    strategy, baseCost, skewAdjustedCost, maxSkew);
            return skewAdjustedCost;
        }

        return baseCost;
    }

    private double applySkewPenalty(String strategy, double baseCost, double skewFactor) {
        double penaltyMultiplier = 1.0;

        switch (strategy) {
            case "SHUFFLE_HASH":
                penaltyMultiplier = 1.0 + (skewFactor - SKEW_THRESHOLD) * SKEW_PENALTY_FACTOR;
                break;

            case "SHUFFLE_SORT":
                penaltyMultiplier = 1.0 + (skewFactor - SKEW_THRESHOLD) * SKEW_PENALTY_FACTOR * 0.5;
                break;

            case "BROADCAST":
                penaltyMultiplier = 1.0 + (skewFactor - SKEW_THRESHOLD) * SKEW_PENALTY_FACTOR * 0.2;
                break;
        }

        return baseCost * penaltyMultiplier;
    }

    public double detectKeySkew(String tableName, String joinKey, int node) {
        String cacheKey = tableName + ":" + joinKey + ":" + node;

        // Check cache first
        if (skewCache.containsKey(cacheKey)) {
            return skewCache.get(cacheKey);
        }

        double skewFactor = 1.0;

        try (Connection conn = getDataSource(node).getConnection();
             Statement stmt = conn.createStatement()) {

            String baseTableName = extractTableName(tableName);
            String schema = extractSchemaName(tableName);

            // Set search path if schema is specified
            if (schema != null && !schema.isEmpty()) {
                stmt.execute("SET search_path TO " + schema);
            }

            String skewQuery = String.format("""
                SELECT 
                    COUNT(*) as total_rows,
                    COUNT(DISTINCT %s) as distinct_keys,
                    MAX(key_count) as max_key_frequency
                FROM (
                    SELECT %s, COUNT(*) as key_count
                    FROM %s 
                    GROUP BY %s
                ) key_distribution
                """, joinKey, joinKey, baseTableName, joinKey);

            ResultSet rs = stmt.executeQuery(skewQuery);
            if (rs.next()) {
                long totalRows = rs.getLong("total_rows");
                long distinctKeys = rs.getLong("distinct_keys");
                long maxFreq = rs.getLong("max_key_frequency");

                if (distinctKeys > 0 && totalRows > 0) {
                    double avgFreq = (double) totalRows / distinctKeys;
                    skewFactor = (double) maxFreq / avgFreq; // Skew factor

                    System.out.printf("🔍 Skew Analysis - Table: %s, Key: %s, Rows: %d, Distinct: %d, MaxFreq: %d, Skew: %.2f%n",
                            tableName, joinKey, totalRows, distinctKeys, maxFreq, skewFactor);
                }
            }

            // Cache the result
            skewCache.put(cacheKey, skewFactor);

        } catch (SQLException e) {
            System.err.printf("Skew detection failed for %s.%s: %s%n", tableName, joinKey, e.getMessage());
            // Fallback to no skew
            skewCache.put(cacheKey, 1.0);
        }

        return skewFactor;
    }

    private String extractTableName(String qualifiedName) {
        if (qualifiedName.contains(".")) {
            return qualifiedName.split("\\.")[1];
        }
        return qualifiedName;
    }

    private String extractSchemaName(String qualifiedName) {
        if (qualifiedName.contains(".")) {
            return qualifiedName.split("\\.")[0];
        }
        return null;
    }

    public void clearSkewCache() {
        skewCache.clear();
        System.out.println("Skew cache cleared");
    }

    public Map<String, Double> getSkewStatistics() {
        return new HashMap<>(skewCache);
    }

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