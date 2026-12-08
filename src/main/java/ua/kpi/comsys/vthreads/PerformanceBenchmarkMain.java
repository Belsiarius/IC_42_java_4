package ua.kpi.comsys.vthreads;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * Load test of the three aggregator implementations.
 *
 * <pre>
 * ./gradlew run
 * ./gradlew run --args="--requests=2000 --warmup=200 --pool-size=50"
 * </pre>
 */
public final class PerformanceBenchmarkMain {

    static final int DEFAULT_REQUESTS = 10_000;
    static final int DEFAULT_WARMUP = 1_000;
    static final int DEFAULT_POOL_SIZE = 200;

    private PerformanceBenchmarkMain() {
    }

    public static void main(String[] args) {
        int requests = DEFAULT_REQUESTS;
        int warmup = DEFAULT_WARMUP;
        int poolSize = DEFAULT_POOL_SIZE;

        for (String arg : args) {
            if (arg.startsWith("--requests=")) {
                requests = parsePositive(arg, "--requests=");
            } else if (arg.startsWith("--warmup=")) {
                warmup = parsePositive(arg, "--warmup=");
            } else if (arg.startsWith("--pool-size=")) {
                poolSize = parsePositive(arg, "--pool-size=");
            } else {
                throw new IllegalArgumentException(
                        "Unknown argument: " + arg + ". Usage: [--requests=N] [--warmup=N] [--pool-size=N]");
            }
        }

        final int pool = poolSize;
        System.out.printf("Benchmark: requests=%d, warmup=%d, platform pool size=%d, JVM=%s%n%n",
                requests, warmup, pool, Runtime.version());

        BenchmarkRunner runner = new BenchmarkRunner();
        List<BenchmarkResult> results = new ArrayList<>();
        results.add(runScenario(runner, "ThreadPool(" + pool + ")", warmup, requests,
                () -> new ThreadPoolFlightHotelAggregator(SimulatedTravelProvider.defaultProviders(), pool)));
        results.add(runScenario(runner, "CompletableFuture(" + pool + ")", warmup, requests,
                () -> new CompletableFutureFlightHotelAggregator(SimulatedTravelProvider.defaultProviders(), pool)));
        results.add(runScenario(runner, "VirtualThreads", warmup, requests,
                () -> new VirtualThreadFlightHotelAggregator(SimulatedTravelProvider.defaultProviders())));

        printTable(results);
    }

    private static BenchmarkResult runScenario(BenchmarkRunner runner, String name, int warmup, int requests,
                                               Supplier<AbstractFlightHotelAggregator> factory) {
        System.out.println("Running " + name + " ...");
        try (AbstractFlightHotelAggregator aggregator = factory.get()) {
            BenchmarkResult result = runner.run(name, aggregator, warmup, requests);
            System.out.printf(Locale.ROOT, "  done in %d ms%n", result.totalTimeMs());
            return result;
        }
    }

    private static void printTable(List<BenchmarkResult> results) {
        System.out.println();
        String header = String.format(Locale.ROOT, "%-22s %12s %12s %10s %10s %10s %9s %9s %9s %7s",
                "Approach", "Total (ms)", "Ops/sec", "p50 (ms)", "p95 (ms)", "p99 (ms)",
                "PeakThr", "Started", "Heap (MB)", "Failed");
        System.out.println(header);
        System.out.println("-".repeat(header.length()));
        for (BenchmarkResult r : results) {
            System.out.println(String.format(Locale.ROOT, "%-22s %12d %12.1f %10.1f %10.1f %10.1f %9d %9d %9d %7d",
                    r.approach(), r.totalTimeMs(), r.throughputOpsPerSec(),
                    r.p50Ms(), r.p95Ms(), r.p99Ms(),
                    r.peakPlatformThreads(), r.startedPlatformThreads(), r.heapUsedMb(), r.failedRequests()));
        }
        System.out.println();
        System.out.println("PeakThr = ThreadMXBean.getPeakThreadCount() (platform threads only, virtual threads are not counted)");
        System.out.println("Started = platform threads started during warm-up + execution");
    }

    private static int parsePositive(String arg, String prefix) {
        try {
            int value = Integer.parseInt(arg.substring(prefix.length()));
            if (value <= 0) {
                throw new IllegalArgumentException(prefix + " must be greater than 0");
            }
            return value;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid number in argument: " + arg, e);
        }
    }
}
