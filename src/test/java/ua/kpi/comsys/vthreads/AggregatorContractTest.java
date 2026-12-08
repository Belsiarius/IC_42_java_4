package ua.kpi.comsys.vthreads;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Behaviour that every implementation (thread pool, CompletableFuture, virtual threads)
 * must satisfy. Concrete test classes only provide {@link #create(List)}.
 */
@Timeout(value = 10, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
abstract class AggregatorContractTest {

    private AbstractFlightHotelAggregator aggregator;

    protected abstract AbstractFlightHotelAggregator create(List<TravelProvider> providers);

    @AfterEach
    void tearDown() {
        if (aggregator != null) {
            aggregator.close();
        }
    }

    protected AbstractFlightHotelAggregator aggregatorOf(TravelProvider... providers) {
        aggregator = create(List.of(providers));
        return aggregator;
    }

    // ---------- helpers ----------

    protected static SearchQuery validQuery() {
        return new SearchQuery("KBP", "LHR", LocalDate.now().plusDays(10));
    }

    protected static TravelOffer offer(String provider, String price) {
        return new TravelOffer(provider, new BigDecimal(price), 4.5, provider + " offer");
    }

    protected static TravelProvider fixed(String name, TravelOffer... offers) {
        return query -> List.of(offers);
    }

    protected static TravelProvider failing() {
        return query -> {
            throw new RuntimeException("Provider timeout");
        };
    }

    protected static TravelProvider sleeping(long millis) {
        return query -> {
            try {
                Thread.sleep(millis);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException(e);
            }
            return List.of();
        };
    }

    // ---------- aggregation ----------

    @Test
    void mergesOffersOfAllProvidersInProviderOrder() {
        AggregatedResult result = aggregatorOf(
                fixed("A", offer("A", "100.00")),
                fixed("B", offer("B", "200.00"), offer("B", "210.00")),
                fixed("C", offer("C", "300.00"))
        ).aggregateOffers(validQuery());

        assertEquals(List.of("A", "B", "B", "C"),
                result.offers().stream().map(TravelOffer::providerName).toList());
    }

    @Test
    void ignoresFailedProviders() {
        AggregatedResult result = aggregatorOf(
                fixed("A", offer("A", "100.00")),
                failing(),
                fixed("C", offer("C", "300.00"))
        ).aggregateOffers(validQuery());

        assertEquals(List.of("A", "C"),
                result.offers().stream().map(TravelOffer::providerName).toList());
    }

    @Test
    void allProvidersFailingGivesEmptyOffersWithoutException() {
        AggregatedResult result = aggregatorOf(failing(), failing(), failing())
                .aggregateOffers(validQuery());

        assertTrue(result.offers().isEmpty());
    }

    @Test
    void resultContainsTraceIdQueryAndExecutionTime() {
        SearchQuery query = validQuery();

        AggregatedResult result = aggregatorOf(fixed("A", offer("A", "100.00"))).aggregateOffers(query);

        assertTrue(result.traceId().startsWith("TRACE-FLIGHT-"));
        assertDoesNotThrow(() -> UUID.fromString(result.traceId().substring("TRACE-FLIGHT-".length())));
        assertEquals(query, result.query());
        assertTrue(result.executionTimeMs() >= 0);
    }

    @Test
    void traceIdsAreUnique() {
        AbstractFlightHotelAggregator agg = aggregatorOf(fixed("A", offer("A", "100.00")));

        assertNotEquals(agg.aggregateOffers(validQuery()).traceId(), agg.aggregateOffers(validQuery()).traceId());
    }

    @Test
    void returnedOffersListIsImmutable() {
        AggregatedResult result = aggregatorOf(fixed("A", offer("A", "100.00"))).aggregateOffers(validQuery());

        assertThrows(UnsupportedOperationException.class, () -> result.offers().add(offer("X", "1.00")));
    }

    // ---------- parallelism ----------

    @Test
    void providersAreQueriedInParallel() {
        AbstractFlightHotelAggregator agg = aggregatorOf(sleeping(150), sleeping(150), sleeping(150));

        long start = System.nanoTime();
        AggregatedResult result = agg.aggregateOffers(validQuery());
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;

        // sequential execution would need >= 450 ms
        assertTrue(elapsedMs < 400, "took " + elapsedMs + " ms");
        assertTrue(result.executionTimeMs() >= 140, "reported " + result.executionTimeMs() + " ms");
    }

    @Test
    void handlesManyConcurrentCallers() throws ExecutionException, InterruptedException {
        AbstractFlightHotelAggregator agg = aggregatorOf(
                fixed("A", offer("A", "100.00")), fixed("B", offer("B", "200.00")), failing());

        try (ExecutorService callers = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<AggregatedResult>> futures = IntStream.range(0, 200)
                    .mapToObj(i -> callers.submit(() -> agg.aggregateOffers(validQuery())))
                    .toList();
            for (Future<AggregatedResult> future : futures) {
                assertEquals(2, future.get().offers().size());
            }
        }
    }

    // ---------- validation ----------

    @Test
    void nullQueryThrows() {
        AbstractFlightHotelAggregator agg = aggregatorOf(fixed("A", offer("A", "100.00")));
        assertThrows(IllegalArgumentException.class, () -> agg.aggregateOffers(null));
    }

    @Test
    void invalidQueriesThrow() {
        AbstractFlightHotelAggregator agg = aggregatorOf(fixed("A", offer("A", "100.00")));
        LocalDate future = LocalDate.now().plusDays(5);

        assertThrows(IllegalArgumentException.class, () -> agg.aggregateOffers(new SearchQuery("kbp", "LHR", future)));
        assertThrows(IllegalArgumentException.class, () -> agg.aggregateOffers(new SearchQuery("KBP", "KBP", future)));
        assertThrows(IllegalArgumentException.class, () -> agg.aggregateOffers(new SearchQuery("KBP", "LHRR", future)));
        assertThrows(IllegalArgumentException.class, () -> agg.aggregateOffers(new SearchQuery("KBP", "LHR", null)));
        assertThrows(IllegalArgumentException.class,
                () -> agg.aggregateOffers(new SearchQuery("KBP", "LHR", LocalDate.now().minusDays(1))));
        assertThrows(IllegalArgumentException.class,
                () -> agg.aggregateOffers(new SearchQuery("KBP", "LHR", LocalDate.now().plusYears(1).plusDays(1))));
    }

    @Test
    void providersAreNotCalledForInvalidQuery() {
        AtomicInteger calls = new AtomicInteger();
        AbstractFlightHotelAggregator agg = aggregatorOf(query -> {
            calls.incrementAndGet();
            return List.of();
        });

        assertThrows(IllegalArgumentException.class,
                () -> agg.aggregateOffers(new SearchQuery("KBP", "KBP", LocalDate.now().plusDays(1))));
        assertEquals(0, calls.get());
    }

    @Test
    void everyProviderIsCalledExactlyOncePerRequest() {
        AtomicInteger calls = new AtomicInteger();
        TravelProvider counting = query -> {
            calls.incrementAndGet();
            return List.of();
        };

        aggregatorOf(counting, counting, counting).aggregateOffers(validQuery());

        assertEquals(3, calls.get());
    }

    // ---------- construction ----------

    @Test
    void nullOrEmptyProvidersThrow() {
        assertThrows(IllegalArgumentException.class, () -> create(null));
        assertThrows(IllegalArgumentException.class, () -> create(List.of()));
    }
}
