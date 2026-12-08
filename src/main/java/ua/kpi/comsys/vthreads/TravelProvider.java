package ua.kpi.comsys.vthreads;

import java.util.List;

/** External data provider. {@link #search} performs blocking I/O and may throw. */
public interface TravelProvider {

    List<TravelOffer> search(SearchQuery query);

    default String name() {
        return getClass().getSimpleName();
    }
}
