package ua.kpi.comsys.vthreads;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Approach 2: asynchronous chains with {@link CompletableFuture}.
 * Providers are queried via supplyAsync(), failures are turned into empty results with
 * exceptionally(), and the results are combined with allOf().
 * A dedicated bounded pool is used (not the common ForkJoinPool), because providers block.
 */
public class CompletableFutureFlightHotelAggregator extends AbstractFlightHotelAggregator {

    private final ExecutorService executor;

    public CompletableFutureFlightHotelAggregator(List<TravelProvider> providers, int poolSize) {
        super(providers);
        if (poolSize <= 0) {
            throw new IllegalArgumentException("poolSize must be greater than 0");
        }
        AtomicInteger counter = new AtomicInteger();
        this.executor = Executors.newFixedThreadPool(poolSize, runnable -> {
            Thread thread = new Thread(runnable, "cf-provider-" + counter.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        });
    }

    @Override
    protected List<TravelOffer> collectOffers(SearchQuery query) {
        List<CompletableFuture<List<TravelOffer>>> futures = providers.stream()
                .map(provider -> CompletableFuture
                        .supplyAsync(() -> provider.search(query), executor)
                        .exceptionally(error -> List.<TravelOffer>of()))
                .toList();

        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();

        return futures.stream()
                .map(CompletableFuture::join)
                .flatMap(List::stream)
                .toList();
    }

    @Override
    public void close() {
        executor.shutdownNow();
    }
}
