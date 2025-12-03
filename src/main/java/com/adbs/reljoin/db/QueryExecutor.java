package com.adbs.reljoin.db;

import com.adbs.reljoin.service.DataTransferService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.*;
import java.util.HashMap;
import java.util.Map;

@Component
public class QueryExecutor {

    private final Map<Integer, DataSource> nodeMap = new HashMap<>();

    @Autowired
    private DataTransferService dataTransferService;

    public QueryExecutor(
            @Qualifier("ordersDataSource") DataSource node1,
            @Qualifier("inventoryDataSource") DataSource node2,
            @Qualifier("transactionsDataSource") DataSource node3,
            @Qualifier("deliveryDataSource") DataSource node4) {

        nodeMap.put(1, node1);
        nodeMap.put(2, node2);
        nodeMap.put(3, node3);
        nodeMap.put(4, node4);
    }

    private DataSource getDataSource(int node) {
        DataSource ds = nodeMap.get(node);
        if (ds == null) {
            throw new IllegalArgumentException("Invalid node: " + node);
        }
        return ds;
    }

    public long getRowCount(String table, int node) {
        String sql = "SELECT COUNT(*) FROM " + table;
        return executeScalar(sql, node);
    }

    public long getTableSize(String table, int node) {
        String tableName = extractTableName(table);
        String sql = "SELECT pg_total_relation_size('" + tableName + "')";
        return executeScalar(sql, node);
    }


    public long executeLocalJoin(String leftTable, String rightTable,
                                 int node, String leftKey, String rightKey) {
        String sql = String.format(
                "SELECT COUNT(*) FROM %s l JOIN %s r ON l.%s = r.%s",
                leftTable, rightTable, leftKey, rightKey
        );
        return executeScalar(sql, node);
    }

    public long executeCrossNodeJoin(String leftTable, String rightTable,
                                     int leftNode, int rightNode,
                                     String leftKey, String rightKey) {

        long leftSize = getTableSize(leftTable, leftNode);
        long rightSize = getTableSize(rightTable, rightNode);

        String sourceTable, targetTable;
        int sourceNode, targetNode;
        String sourceKey, targetKey;

        if (leftSize <= rightSize) {
            // Transfer left table to right node
            sourceTable = leftTable;
            targetTable = "temp_left";
            sourceNode = leftNode;
            targetNode = rightNode;
            sourceKey = leftKey;
            targetKey = rightKey;
        } else {
            // Transfer right table to left node
            sourceTable = rightTable;
            targetTable = "temp_right";
            sourceNode = rightNode;
            targetNode = leftNode;
            sourceKey = rightKey;
            targetKey = leftKey;
        }

        // Transfer data
        dataTransferService.broadcastTable(sourceTable, sourceNode, targetTable, targetNode);

        long result;
        if (leftSize <= rightSize) {
            result = executeLocalJoin(targetTable, rightTable, targetNode, sourceKey, targetKey);
        } else {
            result = executeLocalJoin(leftTable, targetTable, targetNode, targetKey, sourceKey);
        }

        // Cleanup
        cleanupTempTable(targetTable, targetNode);

        return result;
    }

    private void cleanupTempTable(String table, int node) {
        try (Connection conn = getDataSource(node).getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.executeUpdate("DROP TABLE IF EXISTS " + table);
        } catch (SQLException e) {
            System.err.println("Failed to cleanup temp table: " + e.getMessage());
        }
    }

    // Utility methods
    private long executeScalar(String sql, int node) {
        try (Connection conn = getDataSource(node).getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            return rs.next() ? rs.getLong(1) : 0;

        } catch (SQLException e) {
            System.err.println("SQL Error: " + sql + " - " + e.getMessage());
            return 0;
        }
    }

    private String extractTableName(String qualifiedName) {
        return qualifiedName.contains(".") ?
                qualifiedName.split("\\.")[1] : qualifiedName;
    }
}