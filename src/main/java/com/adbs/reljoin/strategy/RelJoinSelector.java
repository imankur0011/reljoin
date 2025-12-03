package com.adbs.reljoin.strategy;

import com.adbs.reljoin.cost.DynamicCostModel;
import com.adbs.reljoin.db.QueryExecutor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class RelJoinSelector {

    @Autowired private QueryExecutor queryExecutor;
    @Autowired private DynamicCostModel costModel;

    @Autowired private BroadcastJoin broadcastJoin;
    @Autowired private ShuffleHashJoin shuffleHashJoin;
    @Autowired private ShuffleSortJoin shuffleSortJoin;

    public JoinStrategy selectBestStrategy(String leftTable, String rightTable,
                                           String leftKey, String rightKey,
                                           int leftNode, int rightNode) {

        // Get statistics
        long leftSize = queryExecutor.getTableSize(leftTable, leftNode);
        long rightSize = queryExecutor.getTableSize(rightTable, rightNode);
        long leftRows = queryExecutor.getRowCount(leftTable, leftNode);
        long rightRows = queryExecutor.getRowCount(rightTable, rightNode);

        System.out.printf("Statistics: %s(size=%d, rows=%d) ⋈ %s(size=%d, rows=%d)%n",
                leftTable, leftSize, leftRows, rightTable, rightSize, rightRows);

        // Use Enhanced RelJoin cost-based selection with skew awareness
        String strategy = costModel.chooseStrategy(
                leftTable, rightTable, leftKey, rightKey,
                leftNode, rightNode, leftSize, rightSize, leftRows, rightRows);

        // Calculate relative size and threshold
        double relativeSize = (double) Math.max(leftSize, rightSize) / Math.min(leftSize, rightSize);
        double threshold = costModel.getBroadcastThreshold();

        System.out.printf("Relative size: %.2f, Broadcast threshold: %.2f%n", relativeSize, threshold);
        System.out.printf("Selected strategy: %s%n", strategy);

        return switch (strategy) {
            case "BROADCAST" -> broadcastJoin;
            case "SHUFFLE_HASH" -> shuffleHashJoin;
            case "SHUFFLE_SORT" -> shuffleSortJoin;
            default -> shuffleHashJoin; // fallback
        };
    }


    public JoinStrategy forceStrategy(String strategyName) {
        return switch (strategyName.toUpperCase()) {
            case "BROADCAST" -> broadcastJoin;
            case "SHUFFLE_HASH" -> shuffleHashJoin;
            case "SHUFFLE_SORT" -> shuffleSortJoin;
            default -> throw new IllegalArgumentException("Unknown strategy: " + strategyName);
        };
    }
}