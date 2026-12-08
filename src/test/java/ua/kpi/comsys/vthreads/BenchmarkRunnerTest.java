package ua.kpi.comsys.vthreads;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(value = 20, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class BenchmarkRunnerTest {

    private final BenchmarkRunner runner = new BenchmarkRunner();

    @Test
    void runsWarmupPlusMeasuredRequestsAndCollectsMetrics() {
        AtomicInteger calls = new AtomicInteger();
        FlightHotelAggregator fake = query -> {
            calls.incrementAndGet();
            return new AggregatedResult("TRACE-FLIGHT-x", query, List.of(), 0);
        };

        BenchmarkResult result = runner.run("fake", fake, 20, 200);

        assertEquals(220, calls.get());
        assertEquals("fake", result.approach());
        assertEquals(200, result.requests());
        assertEquals(0, result.failedRequests());
        assertTrue(result.throughputOpsPerSec() > 0);
        assertTrue(result.p50Ms() <= result.p95Ms() && result.p95Ms() <= result.p99Ms());
        assertTrue(result.peakPlatformThreads() > 0);
        assertTrue(result.startedPlatformThreads() >= 0);
        assertTrue(result.heapUsedMb() > 0);
    }

    @Test
    void countsFailedRequests() {
        FlightHotelAggregator failing = query -> {
            throw new IllegalStateException("boom");
        };

        BenchmarkResult result = runner.run("failing", failing, 0, 50);

        assertEquals(50, result.failedRequests());
    }

    @Test
    void generatedQueriesAreAlwaysValid() {
        for (int i = 0; i < 10_000; i++) {
            SearchQuery query = BenchmarkRunner.queryFor(i);
            assertDoesNotThrow(() -> SearchQueryValidator.validate(query), "request #" + i);
        }
    }

    @Test
    void benchmarksRealVirtualThreadAggregatorWithFastProviders() {
        List<TravelProvider> providers = List.of(
                new SimulatedTravelProvider("A", 1, 5, 0.15),
                new SimulatedTravelProvider("B", 1, 5, 0.15),
                new SimulatedTravelProvider("C", 1, 5, 0.15));

        try (VirtualThreadFlightHotelAggregator aggregator = new VirtualThreadFlightHotelAggregator(providers)) {
            BenchmarkResult result = runner.run("virtual", aggregator, 50, 500);

            assertEquals(0, result.failedRequests());
            assertEquals(500, result.requests());
        }
    }

    @Test
    void invalidArgumentsThrow() {
        FlightHotelAggregator fake = query -> new AggregatedResult("t", query, List.of(), 0);

        assertThrows(IllegalArgumentException.class, () -> runner.run("x", null, 0, 10));
        assertThrows(IllegalArgumentException.class, () -> runner.run("x", fake, -1, 10));
        assertThrows(IllegalArgumentException.class, () -> runner.run("x", fake, 0, 0));
    }
}
