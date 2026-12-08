package ua.kpi.comsys.vthreads;

import org.junit.jupiter.api.Test;

import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.*;

class LatencyStatisticsTest {

    /** 1 ms, 2 ms, ... 100 ms expressed in nanoseconds. */
    private static long[] oneToHundredMs() {
        return LongStream.rangeClosed(1, 100).map(ms -> ms * 1_000_000L).toArray();
    }

    @Test
    void nearestRankPercentiles() {
        long[] data = oneToHundredMs();

        assertEquals(50.0, LatencyStatistics.percentileMs(data, 50), 1e-9);
        assertEquals(95.0, LatencyStatistics.percentileMs(data, 95), 1e-9);
        assertEquals(99.0, LatencyStatistics.percentileMs(data, 99), 1e-9);
        assertEquals(100.0, LatencyStatistics.percentileMs(data, 100), 1e-9);
    }

    @Test
    void worksOnUnsortedInputAndDoesNotModifyIt() {
        long[] data = {3_000_000L, 1_000_000L, 2_000_000L};
        long[] copy = data.clone();

        assertEquals(2.0, LatencyStatistics.percentileMs(data, 50), 1e-9);
        assertArrayEquals(copy, data);
    }

    @Test
    void singleValue() {
        long[] data = {7_000_000L};

        assertEquals(7.0, LatencyStatistics.percentileMs(data, 50), 1e-9);
        assertEquals(7.0, LatencyStatistics.percentileMs(data, 99), 1e-9);
    }

    @Test
    void percentilesAreMonotonic() {
        long[] data = oneToHundredMs();

        double p50 = LatencyStatistics.percentileMs(data, 50);
        double p95 = LatencyStatistics.percentileMs(data, 95);
        double p99 = LatencyStatistics.percentileMs(data, 99);

        assertTrue(p50 <= p95 && p95 <= p99);
    }

    @Test
    void invalidArgumentsThrow() {
        assertThrows(IllegalArgumentException.class, () -> LatencyStatistics.percentileMs(null, 50));
        assertThrows(IllegalArgumentException.class, () -> LatencyStatistics.percentileMs(new long[0], 50));
        assertThrows(IllegalArgumentException.class, () -> LatencyStatistics.percentileMs(new long[]{1}, 0));
        assertThrows(IllegalArgumentException.class, () -> LatencyStatistics.percentileMs(new long[]{1}, 100.1));
    }
}
