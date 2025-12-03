package com.adbs.reljoin.metrics;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@Component
public class GlobalMetricsCollector {

    private final List<MetricEntry> allMetrics = new CopyOnWriteArrayList<>();

    public void addMetric(MetricEntry metric) {
        allMetrics.add(metric);
    }

    public List<MetricEntry> getAllMetrics() {
        return new ArrayList<>(allMetrics);
    }

    public void clearMetrics() {
        allMetrics.clear();
    }

    public int getTotalMetrics() {
        return allMetrics.size();
    }
}