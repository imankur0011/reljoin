package com.adbs.reljoin.controller;

import com.adbs.reljoin.analysis.MetricsAnalyzer;
import com.adbs.reljoin.metrics.GlobalMetricsCollector;
import com.adbs.reljoin.metrics.MetricEntry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/analysis")
public class AnalysisController {

    @Autowired
    private GlobalMetricsCollector metricsCollector;

    @Autowired
    private MetricsAnalyzer metricsAnalyzer;

    @GetMapping("/report")
    public ResponseEntity<Map<String, Object>> generateAnalysisReport() {
        List<MetricEntry> metrics = metricsCollector.getAllMetrics();

        // Get structured analysis data for UI
        Map<String, Object> analysisResult = metricsAnalyzer.analyzeMetrics(metrics);

        return ResponseEntity.ok(analysisResult);
    }

    @GetMapping("/summary")
    public ResponseEntity<Map<String, Object>> getSummary() {
        List<MetricEntry> metrics = metricsCollector.getAllMetrics();

        long totalMetrics = metrics.size();
        long successfulJoins = metrics.stream().filter(m -> m.getResultSize() > 0).count();
        long shuffleHashCount = metrics.stream().filter(m -> "SHUFFLE_HASH".equals(m.getStrategy())).count();
        long broadcastCount = metrics.stream().filter(m -> "BROADCAST_HASH".equals(m.getStrategy())).count();
        long shuffleSortCount = metrics.stream().filter(m -> "SHUFFLE_SORT".equals(m.getStrategy())).count();

        double avgExecutionTime = metrics.stream()
                .mapToDouble(MetricEntry::getElapsedMs)
                .average()
                .orElse(0.0);

        return ResponseEntity.ok(Map.of(
                "totalExperiments", totalMetrics,
                "successfulJoins", successfulJoins,
                "failedJoins", totalMetrics - successfulJoins,
                "strategyDistribution", Map.of(
                        "SHUFFLE_HASH", shuffleHashCount,
                        "BROADCAST_HASH", broadcastCount,
                        "SHUFFLE_SORT", shuffleSortCount
                ),
                "performance", Map.of(
                        "averageExecutionTimeMs", String.format("%.2f", avgExecutionTime),
                        "totalRowsProcessed", metrics.stream().mapToLong(MetricEntry::getResultSize).sum()
                ),
                "analysisReady", totalMetrics > 0
        ));
    }

    @GetMapping("/metrics")
    public ResponseEntity<Map<String, Object>> getAllMetrics() {
        List<MetricEntry> metrics = metricsCollector.getAllMetrics();

        return ResponseEntity.ok(Map.of(
                "totalMetrics", metrics.size(),
                "metrics", metrics,
                "timestamp", System.currentTimeMillis()
        ));
    }

    @DeleteMapping("/clear")
    public ResponseEntity<Map<String, Object>> clearMetrics() {
        int previousCount = metricsCollector.getAllMetrics().size();
        metricsCollector.clearMetrics();

        return ResponseEntity.ok(Map.of(
                "status", "CLEARED",
                "previousMetricsCount", previousCount,
                "currentMetricsCount", 0,
                "message", "All metrics have been cleared."
        ));
    }

    @GetMapping("/csv-status")
    public ResponseEntity<Map<String, Object>> getCsvStatus() {
        java.io.File csvFile = new java.io.File("results/reljoin_analysis.csv");
        return ResponseEntity.ok(Map.of(
                "csvFileExists", csvFile.exists(),
                "csvFilePath", csvFile.getAbsolutePath(),
                "csvFileSize", csvFile.exists() ? csvFile.length() : 0
        ));
    }
}