package com.adbs.reljoin.strategy;

import com.adbs.reljoin.cost.DynamicCostModel;
import com.adbs.reljoin.metrics.MetricEntry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class ShuffleSortJoin extends BaseJoinStrategy {

    @Autowired
    private DynamicCostModel costModel;

    @Override
    public String getName() {
        return "SHUFFLE_SORT";
    }

    @Override
    public long executeJoin(String leftTable, String rightTable,
                            String leftKey, String rightKey,
                            int leftNode, int rightNode) {

        MetricEntry metric = createMetricEntry(leftTable, rightTable);

        try {
            // Get statistics
            long leftSize = queryExecutor.getTableSize(leftTable, leftNode);
            long rightSize = queryExecutor.getTableSize(rightTable, rightNode);
            long leftRows = queryExecutor.getRowCount(leftTable, leftNode);
            long rightRows = queryExecutor.getRowCount(rightTable, rightNode);

            System.out.printf("SHUFFLE_SORT: Partitioning and sorting %s (node %d) ⋈ %s (node %d)%n",
                    leftTable, leftNode, rightTable, rightNode);

            long result;

            if (leftNode == rightNode) {
                // Same node - use local join (sort-merge would be implemented here)
                result = queryExecutor.executeLocalJoin(leftTable, rightTable, leftNode, leftKey, rightKey);
            } else {
                // Cross node - simulate shuffle sort join
                System.out.println("Shuffling both tables with sorting for merge join...");
                result = queryExecutor.executeCrossNodeJoin(leftTable, rightTable,
                        leftNode, rightNode, leftKey, rightKey);
            }

            System.out.printf("Shuffle sort join completed. Result: %d rows%n", result);

            // Calculate costs for metrics
            double broadcastCost = costModel.broadcastCost(leftSize, rightSize);
            double shuffleHashCost = costModel.shuffleHashCost(leftSize, rightSize);
            double shuffleSortCost = costModel.shuffleSortCost(leftSize, rightSize, leftRows, rightRows);

            completeMetricEntry(metric, result, leftRows, rightRows,
                    leftSize, rightSize, broadcastCost, shuffleHashCost, shuffleSortCost,
                    leftKey, rightKey, leftNode, rightNode);
            return result;

        } catch (Exception e) {
            System.err.println("Shuffle sort join failed: " + e.getMessage());
            e.printStackTrace();
            completeMetricEntry(metric, 0); // Call the minimal overload for error case
            return 0;
        }
    }
}