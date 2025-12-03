package com.adbs.reljoin.strategy;


public interface JoinStrategy {
    String getName();
    long executeJoin(String leftTable, String rightTable,
                     String leftKey, String rightKey,
                     int leftNode, int rightNode);
}