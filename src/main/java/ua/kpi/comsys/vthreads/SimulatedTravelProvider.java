package ua.kpi.comsys.vthreads;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.random.RandomGenerator;

/**
 * Simulates a remote provider: blocks with {@link Thread#sleep(long)} for a random time
 * and fails with {@code RuntimeException("Provider timeout")} with a given probability.
 */
public class SimulatedTravelProvider implements TravelProvider {

    public static final long DEFAULT_MIN_DELAY_MS = 200;
    public static final long DEFAULT_MAX_DELAY_MS = 800;
    public static final double DEFAULT_FAILURE_PROBABILITY = 0.15;

    private final String name;
    private final long minDelayMs;
    private final long maxDelayMs;
    private final double failureProbability;

    public SimulatedTravelProvider(String name, long minDelayMs, long maxDelayMs, double failureProbability) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name cannot be null or blank");
        }
        if (minDelayMs < 0 || maxDelayMs < minDelayMs) {
            throw new IllegalArgumentException("delay range must satisfy 0 <= min <= max");
        }
        if (failureProbability < 0.0 || failureProbability > 1.0) {
            throw new IllegalArgumentException("failureProbability must be in [0, 1]");
        }
        this.name = name;
        this.minDelayMs = minDelayMs;
        this.maxDelayMs = maxDelayMs;
        this.failureProbability = failureProbability;
    }

    /** Provider with the delays and failure rate required by the assignment (200-800 ms, 15%). */
    public static SimulatedTravelProvider standard(String name) {
        return new SimulatedTravelProvider(name, DEFAULT_MIN_DELAY_MS, DEFAULT_MAX_DELAY_MS,
                DEFAULT_FAILURE_PROBABILITY);
    }

    public static List<TravelProvider> defaultProviders() {
        return List.of(standard("SkyScanner"), standard("Booking"), standard("Expedia"));
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public List<TravelOffer> search(SearchQuery query) {
        if (query == null) {
            throw new IllegalArgumentException("query cannot be null");
        }
        RandomGenerator rnd = ThreadLocalRandom.current();

        sleep(rnd.nextLong(minDelayMs, maxDelayMs + 1));

        if (rnd.nextDouble() < failureProbability) {
            throw new RuntimeException("Provider timeout");
        }

        int count = rnd.nextInt(1, 4);
        List<TravelOffer> offers = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            // price in cents: 5000..250000 -> [50.00, 2500.00] USD
            BigDecimal price = BigDecimal.valueOf(rnd.nextLong(5_000, 250_001), 2);
            // rating rounded to 1 decimal: [1.0, 5.0]
            double rating = Math.round((1.0 + rnd.nextDouble() * 4.0) * 10.0) / 10.0;
            String details = "%s: %s -> %s on %s (option %d)".formatted(
                    name, query.origin(), query.destination(), query.date(), i + 1);
            offers.add(new TravelOffer(name, price, rating, details));
        }
        return offers;
    }

    private static void sleep(long delayMs) {
        if (delayMs <= 0) {
            return;
        }
        try {
            Thread.sleep(delayMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Provider interrupted", e);
        }
    }
}
