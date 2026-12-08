package ua.kpi.comsys.vthreads;

import java.time.LocalDate;
import java.util.regex.Pattern;

/**
 * Strict validation of {@link SearchQuery}:
 * <ul>
 *   <li>origin / destination: 3 uppercase latin letters (IATA code), destination != origin;</li>
 *   <li>date: from today up to today + 1 year (both bounds inclusive).</li>
 * </ul>
 */
public final class SearchQueryValidator {

    private static final Pattern IATA = Pattern.compile("[A-Z]{3}");

    private SearchQueryValidator() {
    }

    public static void validate(SearchQuery query) {
        validate(query, LocalDate.now());
    }

    /** Overload with an explicit "today" so that the date boundaries can be tested deterministically. */
    public static void validate(SearchQuery query, LocalDate today) {
        if (query == null) {
            throw new IllegalArgumentException("query cannot be null");
        }
        requireIata(query.origin(), "origin");
        requireIata(query.destination(), "destination");
        if (query.origin().equals(query.destination())) {
            throw new IllegalArgumentException("destination must differ from origin");
        }
        LocalDate date = query.date();
        if (date == null) {
            throw new IllegalArgumentException("date cannot be null");
        }
        if (date.isBefore(today) || date.isAfter(today.plusYears(1))) {
            throw new IllegalArgumentException(
                    "date must be between " + today + " and " + today.plusYears(1));
        }
    }

    private static void requireIata(String value, String field) {
        if (value == null || !IATA.matcher(value).matches()) {
            throw new IllegalArgumentException(field + " must be a 3-letter uppercase IATA code");
        }
    }
}
