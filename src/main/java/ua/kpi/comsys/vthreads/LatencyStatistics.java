package ua.kpi.comsys.vthreads;

import java.util.Arrays;

public final class LatencyStatistics {

    private LatencyStatistics() {
    }

    /**
     * Nearest-rank percentile.
     *
     * @param latenciesNanos measured latencies in nanoseconds (not modified)
     * @param percentile     value in (0, 100]
     * @return latency in milliseconds
     */
    public static double percentileMs(long[] latenciesNanos, double percentile) {
        if (latenciesNanos == null || latenciesNanos.length == 0) {
            throw new IllegalArgumentException("latencies cannot be null or empty");
        }
        if (percentile <= 0 || percentile > 100) {
            throw new IllegalArgumentException("percentile must be in (0, 100]");
        }
        long[] sorted = latenciesNanos.clone();
        Arrays.sort(sorted);
        int rank = (int) Math.ceil(percentile * sorted.length / 100.0);
        int index = Math.max(rank, 1) - 1;
        return sorted[index] / 1_000_000.0;
    }
}
