package com.adbs.reljoin.strategy;

import com.adbs.reljoin.cost.DynamicCostModel;
import com.adbs.reljoin.metrics.MetricEntry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class BroadcastJoin extends BaseJoinStrategy {

    @Autowired
    private DynamicCostModel costModel;

    @Override
    public String getName() {
        return "BROADCAST_HASH";
    }

    @Override
    public long executeJoin(String leftTable, String rightTable,
                            String leftKey, String rightKey,
                            int leftNode, int rightNode) {

        MetricEntry metric = createMetricEntry(leftTable, rightTable);

        try {
            // Get statistics for metrics
            long leftSize = queryExecutor.getTableSize(leftTable, leftNode);
            long rightSize = queryExecutor.getTableSize(rightTable, rightNode);
            long leftRows = queryExecutor.getRowCount(leftTable, leftNode);
            long rightRows = queryExecutor.getRowCount(rightTable, rightNode);

            long result;

            if (leftNode == rightNode) {
                // Same node - simple local join
                System.out.println("Same node join - using local execution");
                result = queryExecutor.executeLocalJoin(leftTable, rightTable, leftNode, leftKey, rightKey);
            } else {
                // Cross node - use broadcast (send smaller table to larger table's node)
                boolean broadcastLeft = leftSize <= rightSize;
                String broadcastTable = broadcastLeft ? leftTable : rightTable;
                String targetTable = broadcastLeft ? rightTable : leftTable;
                int broadcastNode = broadcastLeft ? leftNode : rightNode;
                int targetNode = broadcastLeft ? rightNode : leftNode;

                System.out.printf("BROADCAST: %s (node %d, size=%d) → %s (node %d, size=%d)%n",
                        broadcastTable, broadcastNode, broadcastLeft ? leftSize : rightSize,
                        targetTable, targetNode, broadcastLeft ? rightSize : leftSize);

                result = queryExecutor.executeCrossNodeJoin(leftTable, rightTable,
                        leftNode, rightNode, leftKey, rightKey);
            }

            // Calculate costs for metrics
            double broadcastCost = costModel.broadcastCost(leftSize, rightSize);
            double shuffleHashCost = costModel.shuffleHashCost(leftSize, rightSize);
            double shuffleSortCost = costModel.shuffleSortCost(leftSize, rightSize, leftRows, rightRows);

            completeMetricEntry(metric, result, leftRows, rightRows,
                    leftSize, rightSize, broadcastCost, shuffleHashCost, shuffleSortCost,
                    leftKey, rightKey, leftNode, rightNode);
            return result;

        } catch (Exception e) {
            System.err.println("Broadcast join failed: " + e.getMessage());
            e.printStackTrace();
            completeMetricEntry(metric, 0); // Call the minimal overload for error case
            return 0;
        }
    }
}