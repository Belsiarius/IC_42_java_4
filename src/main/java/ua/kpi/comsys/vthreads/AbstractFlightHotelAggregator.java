package ua.kpi.comsys.vthreads;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * Template method: validation, timing, traceId and result packing are shared;
 * subclasses only decide HOW the providers are queried (thread pool / CompletableFuture / virtual threads).
 */
public abstract class AbstractFlightHotelAggregator implements FlightHotelAggregator, AutoCloseable {

    protected final List<TravelProvider> providers;

    protected AbstractFlightHotelAggregator(List<TravelProvider> providers) {
        if (providers == null || providers.isEmpty() || providers.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("providers must be a non-empty list without nulls");
        }
        this.providers = List.copyOf(providers);
    }

    @Override
    public final AggregatedResult aggregateOffers(SearchQuery query) {
        SearchQueryValidator.validate(query);

        long start = System.nanoTime();
        List<TravelOffer> offers = collectOffers(query);
        long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);

        return new AggregatedResult(
                "TRACE-FLIGHT-" + UUID.randomUUID(),
                query,
                List.copyOf(offers),
                elapsedMs);
    }

    /** Queries all providers in parallel and returns offers of the successful ones (failed ones are ignored). */
    protected abstract List<TravelOffer> collectOffers(SearchQuery query);

    @Override
    public abstract void close();

    /** Merges results of completed futures in provider order, silently skipping failed ones. */
    protected static List<TravelOffer> mergeSuccessful(List<? extends Future<List<TravelOffer>>> futures) {
        List<TravelOffer> merged = new ArrayList<>();
        for (Future<List<TravelOffer>> future : futures) {
            try {
                merged.addAll(future.get());
            } catch (ExecutionException | CancellationException ignored) {
                // provider failed -> its result is ignored
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while waiting for providers", e);
            }
        }
        return merged;
    }
}
