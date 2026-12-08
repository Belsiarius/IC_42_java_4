package ua.kpi.comsys.vthreads;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Approach 3: one cheap virtual thread per provider call.
 * Blocking Thread.sleep() only parks the virtual thread, the carrier (OS) thread is released,
 * so there is no pool-size bottleneck.
 */
public class VirtualThreadFlightHotelAggregator extends AbstractFlightHotelAggregator {

    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public VirtualThreadFlightHotelAggregator(List<TravelProvider> providers) {
        super(providers);
    }

    @Override
    protected List<TravelOffer> collectOffers(SearchQuery query) {
        List<Callable<List<TravelOffer>>> tasks = providers.stream()
                .map(provider -> (Callable<List<TravelOffer>>) () -> provider.search(query))
                .toList();
        try {
            List<Future<List<TravelOffer>>> futures = executor.invokeAll(tasks);
            return mergeSuccessful(futures);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for providers", e);
        }
    }

    @Override
    public void close() {
        executor.close();
    }
}
