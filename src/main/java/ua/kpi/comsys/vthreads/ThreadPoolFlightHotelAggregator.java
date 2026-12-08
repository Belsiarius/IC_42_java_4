package ua.kpi.comsys.vthreads;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** Approach 1: classic model - a bounded pool of platform (OS) threads. */
public class ThreadPoolFlightHotelAggregator extends AbstractFlightHotelAggregator {

    private final ThreadPoolExecutor pool;

    public ThreadPoolFlightHotelAggregator(List<TravelProvider> providers, int poolSize) {
        super(providers);
        if (poolSize <= 0) {
            throw new IllegalArgumentException("poolSize must be greater than 0");
        }
        AtomicInteger counter = new AtomicInteger();
        this.pool = new ThreadPoolExecutor(
                poolSize, poolSize, 0L, TimeUnit.MILLISECONDS,
                new LinkedBlockingQueue<>(),
                runnable -> {
                    Thread thread = new Thread(runnable, "tp-provider-" + counter.incrementAndGet());
                    thread.setDaemon(true);
                    return thread;
                });
    }

    @Override
    protected List<TravelOffer> collectOffers(SearchQuery query) {
        List<Callable<List<TravelOffer>>> tasks = providers.stream()
                .map(provider -> (Callable<List<TravelOffer>>) () -> provider.search(query))
                .toList();
        try {
            List<Future<List<TravelOffer>>> futures = pool.invokeAll(tasks);
            return mergeSuccessful(futures);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for providers", e);
        }
    }

    @Override
    public void close() {
        pool.shutdownNow();
    }
}
