package ua.kpi.comsys.vthreads;

public record BenchmarkResult(
        String approach,
        int requests,
        long totalTimeMs,
        double throughputOpsPerSec,
        double p50Ms,
        double p95Ms,
        double p99Ms,
        int peakPlatformThreads,
        long startedPlatformThreads,
        long heapUsedMb,
        int failedRequests
) {}
