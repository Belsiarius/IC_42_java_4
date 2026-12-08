package ua.kpi.comsys.vthreads;

public record AggregatedResult(
        String traceId,
        SearchQuery query,
        java.util.List<TravelOffer> offers,
        long executionTimeMs
) {}
