package ua.kpi.comsys.vthreads;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;

class ThreadPoolFlightHotelAggregatorTest extends AggregatorContractTest {

    @Override
    protected AbstractFlightHotelAggregator create(List<TravelProvider> providers) {
        return new ThreadPoolFlightHotelAggregator(providers, 10);
    }

    @Test
    void invalidPoolSizeThrows() {
        List<TravelProvider> providers = SimulatedTravelProvider.defaultProviders();
        assertThrows(IllegalArgumentException.class, () -> new ThreadPoolFlightHotelAggregator(providers, 0));
        assertThrows(IllegalArgumentException.class, () -> new ThreadPoolFlightHotelAggregator(providers, -5));
    }
}
