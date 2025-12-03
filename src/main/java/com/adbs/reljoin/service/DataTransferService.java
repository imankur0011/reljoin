package com.adbs.reljoin.service;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.*;

@Service
public class DataTransferService {

    private final DataSource node1;
    private final DataSource node2;
    private final DataSource node3;
    private final DataSource node4;

    public DataTransferService(
            @Qualifier("ordersDataSource") DataSource node1,
            @Qualifier("inventoryDataSource") DataSource node2,
            @Qualifier("transactionsDataSource") DataSource node3,
            @Qualifier("deliveryDataSource") DataSource node4) {
        this.node1 = node1;
        this.node2 = node2;
        this.node3 = node3;
        this.node4 = node4;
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

    public void broadcastTable(String sourceTable, int sourceNode, String targetTable, int targetNode) {
        System.out.printf("Broadcasting %s from node %d to node %d as %s%n",
                sourceTable, sourceNode, targetNode, targetTable);

        DataSource sourceDs = getDataSource(sourceNode);
        DataSource targetDs = getDataSource(targetNode);

        try (Connection sourceConn = sourceDs.getConnection();
             Connection targetConn = targetDs.getConnection();
             Statement sourceStmt = sourceConn.createStatement();
             ResultSet rs = sourceStmt.executeQuery("SELECT * FROM " + sourceTable)) {

            // Get column metadata to create proper target table
            ResultSetMetaData metaData = rs.getMetaData();
            int columnCount = metaData.getColumnCount();

            // Create target table with proper schema
            createTableFromMetadata(targetConn, targetTable, metaData);

            // Clear target table
            try (Statement clearStmt = targetConn.createStatement()) {
                clearStmt.executeUpdate("DELETE FROM " + targetTable);
            }

            // Insert data with proper type handling
            String insertSql = buildInsertSql(targetTable, columnCount);
            try (PreparedStatement insertStmt = targetConn.prepareStatement(insertSql)) {
                int batchCount = 0;
                while (rs.next()) {
                    for (int i = 1; i <= columnCount; i++) {
                        Object value = rs.getObject(i);
                        insertStmt.setObject(i, value);
                    }
                    insertStmt.addBatch();
                    batchCount++;

                    if (batchCount % 100 == 0) {
                        insertStmt.executeBatch();
                    }
                }
                insertStmt.executeBatch();
            }

            System.out.printf("Broadcast completed: %d rows copied%n", getRowCount(targetTable, targetNode));

        } catch (SQLException e) {
            System.err.println("Broadcast failed: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void createTableFromMetadata(Connection targetConn, String targetTable,
                                         ResultSetMetaData metaData) throws SQLException {
        StringBuilder createSql = new StringBuilder("CREATE TABLE IF NOT EXISTS " + targetTable + " (");

        try (Statement dropStmt = targetConn.createStatement()) {
            dropStmt.executeUpdate("DROP TABLE IF EXISTS " + targetTable);
        } catch (SQLException e) {
            // Ignore if table doesn't exist
        }

        for (int i = 1; i <= metaData.getColumnCount(); i++) {
            String columnName = metaData.getColumnName(i);
            String columnType = getColumnType(metaData, i);

            createSql.append(columnName).append(" ").append(columnType);
            if (i < metaData.getColumnCount()) {
                createSql.append(", ");
            }
        }
        createSql.append(")");

        try (Statement createStmt = targetConn.createStatement()) {
            createStmt.executeUpdate(createSql.toString());
            System.out.println("Created table: " + targetTable);
        }
    }

    private String getColumnType(ResultSetMetaData metaData, int columnIndex) throws SQLException {
        int type = metaData.getColumnType(columnIndex);
        int precision = metaData.getPrecision(columnIndex);
        int scale = metaData.getScale(columnIndex);

        return switch (type) {
            case Types.INTEGER -> "INTEGER";
            case Types.BIGINT -> "BIGINT";
            case Types.SMALLINT -> "SMALLINT";
            case Types.DOUBLE, Types.FLOAT -> "DOUBLE PRECISION";
            case Types.DECIMAL, Types.NUMERIC -> "NUMERIC(" + precision + "," + scale + ")";
            case Types.VARCHAR, Types.CHAR, Types.LONGVARCHAR -> "VARCHAR(" + Math.min(precision, 1000) + ")";
            case Types.TIMESTAMP, Types.TIMESTAMP_WITH_TIMEZONE -> "TIMESTAMP";
            case Types.DATE -> "DATE";
            case Types.BOOLEAN -> "BOOLEAN";
            case Types.BLOB -> "BYTEA";
            case Types.CLOB -> "TEXT";
            default -> "TEXT"; // fallback
        };
    }

    private String buildInsertSql(String tableName, int columnCount) {
        StringBuilder sql = new StringBuilder("INSERT INTO " + tableName + " VALUES (");
        for (int i = 0; i < columnCount; i++) {
            sql.append("?");
            if (i < columnCount - 1) {
                sql.append(",");
            }
        }
        sql.append(")");
        return sql.toString();
    }

    private long getRowCount(String table, int node) {
        try (Connection conn = getDataSource(node).getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM " + table)) {
            return rs.next() ? rs.getLong(1) : 0;
        } catch (SQLException e) {
            return 0;
        }
    }
}