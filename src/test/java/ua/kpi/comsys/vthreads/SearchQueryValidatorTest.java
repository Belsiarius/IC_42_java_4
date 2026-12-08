package ua.kpi.comsys.vthreads;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SearchQueryValidatorTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 6, 15);

    private static SearchQuery query(String origin, String destination, LocalDate date) {
        return new SearchQuery(origin, destination, date);
    }

    private static void assertInvalid(SearchQuery query) {
        assertThrows(IllegalArgumentException.class, () -> SearchQueryValidator.validate(query, TODAY));
    }

    @Test
    void validQueryPasses() {
        assertDoesNotThrow(() -> SearchQueryValidator.validate(query("KBP", "LHR", TODAY.plusDays(10)), TODAY));
    }

    @Test
    void nullQueryThrows() {
        assertInvalid(null);
    }

    @Test
    void nullOriginThrows() {
        assertInvalid(query(null, "LHR", TODAY.plusDays(1)));
    }

    @Test
    void nullDestinationThrows() {
        assertInvalid(query("KBP", null, TODAY.plusDays(1)));
    }

    @Test
    void nullDateThrows() {
        assertInvalid(query("KBP", "LHR", null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "KB", "KBPX", "kbp", "KbP", "K1P", "123", "KB ", " KBP", "ЛХР"})
    void invalidOriginThrows(String origin) {
        assertInvalid(query(origin, "LHR", TODAY.plusDays(1)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "LH", "LHRR", "lhr", "L-R", "12A"})
    void invalidDestinationThrows(String destination) {
        assertInvalid(query("KBP", destination, TODAY.plusDays(1)));
    }

    @Test
    void sameOriginAndDestinationThrows() {
        assertInvalid(query("KBP", "KBP", TODAY.plusDays(1)));
    }

    @Test
    void pastDateThrows() {
        assertInvalid(query("KBP", "LHR", TODAY.minusDays(1)));
    }

    @Test
    void todayIsAllowed() {
        assertDoesNotThrow(() -> SearchQueryValidator.validate(query("KBP", "LHR", TODAY), TODAY));
    }

    @Test
    void exactlyOneYearAheadIsAllowed() {
        assertDoesNotThrow(() ->
                SearchQueryValidator.validate(query("KBP", "LHR", TODAY.plusYears(1)), TODAY));
    }

    @Test
    void moreThanOneYearAheadThrows() {
        assertInvalid(query("KBP", "LHR", TODAY.plusYears(1).plusDays(1)));
    }

    @Test
    void validateWithoutExplicitTodayUsesSystemDate() {
        assertDoesNotThrow(() ->
                SearchQueryValidator.validate(query("JFK", "CDG", LocalDate.now().plusDays(30))));
        assertThrows(IllegalArgumentException.class, () ->
                SearchQueryValidator.validate(query("JFK", "CDG", LocalDate.now().minusDays(1))));
    }
}
