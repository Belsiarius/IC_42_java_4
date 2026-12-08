package ua.kpi.comsys.vthreads;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VirtualThreadFlightHotelAggregatorTest extends AggregatorContractTest {

    @Override
    protected AbstractFlightHotelAggregator create(List<TravelProvider> providers) {
        return new VirtualThreadFlightHotelAggregator(providers);
    }

    /**
     * 3000 requests x 3 providers x 100 ms of blocking. A pool of 10 platform threads would need
     * about 3000*3*0.1/10 = 90 s; virtual threads must finish in a couple of seconds.
     */
    @Test
    @Timeout(value = 8, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
    void blockingProvidersScaleToThousandsOfConcurrentRequests() throws Exception {
        AbstractFlightHotelAggregator agg = aggregatorOf(sleeping(100), sleeping(100), sleeping(100));
        SearchQuery query = new SearchQuery("KBP", "LHR", LocalDate.now().plusDays(3));

        long start = System.nanoTime();
        try (ExecutorService callers = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<AggregatedResult>> futures = IntStream.range(0, 3_000)
                    .mapToObj(i -> callers.submit(() -> agg.aggregateOffers(query)))
                    .toList();
            for (Future<AggregatedResult> future : futures) {
                assertEquals(query, future.get().query());
            }
        }
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;

        assertTrue(elapsedMs < 6_000, "took " + elapsedMs + " ms");
    }
}
