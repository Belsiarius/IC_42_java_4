package ua.kpi.comsys.vthreads;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.time.LocalDate;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Runs the load against one aggregator: warm-up phase, then the measured execution phase.
 *
 * <p>Requests are issued by a neutral load generator (one virtual thread per request), so
 * all {@code requests} calls are in flight at the same time and the number of platform threads
 * seen by {@link ThreadMXBean} is caused by the aggregator under test, not by the generator.
 */
public class BenchmarkRunner {

    private static final String[] AIRPORTS = {"KBP", "LHR", "JFK", "CDG", "FRA"};

    public BenchmarkResult run(String approach, FlightHotelAggregator aggregator, int warmupRequests, int requests) {
        if (aggregator == null) {
            throw new IllegalArgumentException("aggregator cannot be null");
        }
        if (warmupRequests < 0 || requests <= 0) {
            throw new IllegalArgumentException("warmupRequests must be >= 0 and requests must be > 0");
        }

        System.gc();
        ThreadMXBean threads = ManagementFactory.getThreadMXBean();
        threads.resetPeakThreadCount();
        long startedBefore = threads.getTotalStartedThreadCount();

        // Phase 1: warm-up (JIT), results are discarded
        if (warmupRequests > 0) {
            executeLoad(aggregator, warmupRequests, new long[warmupRequests], new AtomicInteger());
        }

        // Phase 2: measured execution
        long[] latenciesNanos = new long[requests];
        AtomicInteger failures = new AtomicInteger();
        long start = System.nanoTime();
        executeLoad(aggregator, requests, latenciesNanos, failures);
        long totalNanos = System.nanoTime() - start;

        int peakThreads = threads.getPeakThreadCount();
        long startedThreads = threads.getTotalStartedThreadCount() - startedBefore;
        long heapMb = usedHeapMb();

        double totalSeconds = totalNanos / 1_000_000_000.0;
        return new BenchmarkResult(
                approach,
                requests,
                TimeUnit.NANOSECONDS.toMillis(totalNanos),
                requests / totalSeconds,
                LatencyStatistics.percentileMs(latenciesNanos, 50),
                LatencyStatistics.percentileMs(latenciesNanos, 95),
                LatencyStatistics.percentileMs(latenciesNanos, 99),
                peakThreads,
                startedThreads,
                heapMb,
                failures.get());
    }

    private void executeLoad(FlightHotelAggregator aggregator, int count, long[] latenciesNanos,
                             AtomicInteger failures) {
        try (ExecutorService generator = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < count; i++) {
                final int index = i;
                generator.submit(() -> {
                    long begin = System.nanoTime();
                    try {
                        aggregator.aggregateOffers(queryFor(index));
                    } catch (RuntimeException e) {
                        failures.incrementAndGet();
                    } finally {
                        latenciesNanos[index] = System.nanoTime() - begin;
                    }
                });
            }
        } // close() waits until all submitted requests are finished
    }

    /** Deterministic valid query for request number {@code i}: origin != destination, date within a year. */
    static SearchQuery queryFor(int i) {
        int originIndex = i % AIRPORTS.length;
        int offset = 1 + (i / AIRPORTS.length) % (AIRPORTS.length - 1); // 1..4 -> never equals origin
        String destination = AIRPORTS[(originIndex + offset) % AIRPORTS.length];
        return new SearchQuery(AIRPORTS[originIndex], destination, LocalDate.now().plusDays(1 + i % 300));
    }

    static long usedHeapMb() {
        Runtime runtime = Runtime.getRuntime();
        return (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024);
    }
}
