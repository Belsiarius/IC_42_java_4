package ua.kpi.comsys.vthreads;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SimulatedTravelProviderTest {

    private static final SearchQuery QUERY = new SearchQuery("KBP", "LHR", LocalDate.now().plusDays(5));
    private static final BigDecimal MIN_PRICE = new BigDecimal("50.00");
    private static final BigDecimal MAX_PRICE = new BigDecimal("2500.00");

    @Test
    void generatedOffersRespectPriceAndRatingRanges() {
        SimulatedTravelProvider provider = new SimulatedTravelProvider("Test", 0, 0, 0.0);

        for (int i = 0; i < 2_000; i++) {
            for (TravelOffer offer : provider.search(QUERY)) {
                assertEquals("Test", offer.providerName());
                assertTrue(offer.price().compareTo(MIN_PRICE) >= 0, "price too low: " + offer.price());
                assertTrue(offer.price().compareTo(MAX_PRICE) <= 0, "price too high: " + offer.price());
                assertTrue(offer.rating() >= 1.0 && offer.rating() <= 5.0, "rating: " + offer.rating());
                assertFalse(offer.details().isBlank());
            }
        }
    }

    @Test
    void returnsAtLeastOneOffer() {
        SimulatedTravelProvider provider = new SimulatedTravelProvider("Test", 0, 0, 0.0);
        for (int i = 0; i < 200; i++) {
            assertFalse(provider.search(QUERY).isEmpty());
        }
    }

    @Test
    void alwaysFailsWhenProbabilityIsOne() {
        SimulatedTravelProvider provider = new SimulatedTravelProvider("Test", 0, 0, 1.0);

        RuntimeException error = assertThrows(RuntimeException.class, () -> provider.search(QUERY));
        assertEquals("Provider timeout", error.getMessage());
    }

    @Test
    void neverFailsWhenProbabilityIsZero() {
        SimulatedTravelProvider provider = new SimulatedTravelProvider("Test", 0, 0, 0.0);
        for (int i = 0; i < 1_000; i++) {
            assertDoesNotThrow(() -> provider.search(QUERY));
        }
    }

    @Test
    void failureRateIsCloseToConfiguredProbability() {
        SimulatedTravelProvider provider = new SimulatedTravelProvider("Test", 0, 0, 0.15);
        int attempts = 20_000;
        int failures = 0;
        for (int i = 0; i < attempts; i++) {
            try {
                provider.search(QUERY);
            } catch (RuntimeException e) {
                failures++;
            }
        }
        double rate = failures / (double) attempts;
        assertTrue(rate > 0.12 && rate < 0.18, "failure rate was " + rate);
    }

    @Test
    void blocksForAtLeastTheMinimumDelay() {
        SimulatedTravelProvider provider = new SimulatedTravelProvider("Test", 60, 60, 0.0);

        long start = System.nanoTime();
        provider.search(QUERY);
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;

        assertTrue(elapsedMs >= 55, "elapsed " + elapsedMs + " ms");
    }

    @Test
    void standardProviderUsesAssignmentParameters() {
        assertEquals(200, SimulatedTravelProvider.DEFAULT_MIN_DELAY_MS);
        assertEquals(800, SimulatedTravelProvider.DEFAULT_MAX_DELAY_MS);
        assertEquals(0.15, SimulatedTravelProvider.DEFAULT_FAILURE_PROBABILITY);
    }

    @Test
    void defaultProvidersAreSkyScannerBookingExpedia() {
        List<TravelProvider> providers = SimulatedTravelProvider.defaultProviders();

        assertEquals(List.of("SkyScanner", "Booking", "Expedia"),
                providers.stream().map(TravelProvider::name).toList());
    }

    @Test
    void nullQueryThrows() {
        SimulatedTravelProvider provider = new SimulatedTravelProvider("Test", 0, 0, 0.0);
        assertThrows(IllegalArgumentException.class, () -> provider.search(null));
    }

    @Test
    void invalidConstructorArgumentsThrow() {
        assertThrows(IllegalArgumentException.class, () -> new SimulatedTravelProvider(null, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new SimulatedTravelProvider(" ", 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new SimulatedTravelProvider("T", -1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new SimulatedTravelProvider("T", 10, 5, 0));
        assertThrows(IllegalArgumentException.class, () -> new SimulatedTravelProvider("T", 0, 0, -0.1));
        assertThrows(IllegalArgumentException.class, () -> new SimulatedTravelProvider("T", 0, 0, 1.1));
    }
}
