package test.java.com.campus.reservations;

import main.java.com.campus.reservations.integration.ResourceView;
import main.java.com.campus.reservations.model.TimeSlot;
import main.java.com.campus.reservations.service.ResourceSearchService;
import main.java.com.campus.reservations.service.SearchCriteria;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static test.java.com.campus.reservations.TestEnv.*;

class ResourceSearchServiceTest {

    private TestEnv env;
    private ResourceSearchService search;

    @BeforeEach
    void setUp() {
        env = new TestEnv();
        search = new ResourceSearchService(env.provider, env.checker);
    }

    private static Set<String> set(String... items) { return new HashSet<>(Arrays.asList(items)); }

    private static List<String> ids(List<ResourceView> resources) {
        List<String> out = new ArrayList<>();
        for (ResourceView r : resources) out.add(r.getId());
        return out;
    }

    @Test @DisplayName("no criteria (null or empty) returns everything, best-fit (smallest capacity) first")
    void noCriteria() {
        assertEquals(Arrays.asList("R2", "R1", "L1", "H1"), ids(search.search(null)));
        assertEquals(Arrays.asList("R2", "R1", "L1", "H1"), ids(search.search(SearchCriteria.none())));
    }

    @Test @DisplayName("filter by minimum capacity (inclusive)")
    void capacity() {
        assertEquals(Arrays.asList("R1", "L1", "H1"), ids(search.search(new SearchCriteria(10, null, null, null))));
        assertEquals(Arrays.asList("H1"), ids(search.search(new SearchCriteria(21, null, null, null))));
        assertEquals(4, search.search(new SearchCriteria(0, null, null, null)).size());
    }

    @Test @DisplayName("equipment matching is case-insensitive and ignores surrounding spaces")
    void equipmentCaseInsensitive() {
        assertEquals(Arrays.asList("R1", "H1"), ids(search.search(new SearchCriteria(null, set("projector"), null, null))));
        assertEquals(Arrays.asList("R1", "H1"), ids(search.search(new SearchCriteria(null, set("  PROJECTOR "), null, null))));
        assertEquals(Arrays.asList("L1"), ids(search.search(new SearchCriteria(null, set("fume hood"), null, null))));
    }

    @Test @DisplayName("all required equipment must be present")
    void equipmentAllRequired() {
        assertEquals(Arrays.asList("R1"), ids(search.search(new SearchCriteria(null, set("projector", "whiteboard"), null, null))));
        assertTrue(search.search(new SearchCriteria(null, set("projector", "microscope"), null, null)).isEmpty());
    }

    @Test @DisplayName("blank equipment entries are ignored")
    void blankEquipmentIgnored() {
        assertEquals(4, search.search(new SearchCriteria(null, set("", "   "), null, null)).size());
    }

    @Test @DisplayName("accessibility only: true filters, false/null does not")
    void accessibility() {
        assertEquals(Arrays.asList("R1", "L1", "H1"), ids(search.search(new SearchCriteria(null, null, true, null))));
        assertEquals(4, search.search(new SearchCriteria(null, null, false, null)).size());
        assertEquals(4, search.search(new SearchCriteria(null, null, null, null)).size());
    }

    @Test @DisplayName("combined filters")
    void combined() {
        assertEquals(Arrays.asList("R1"),
                ids(search.search(new SearchCriteria(6, set("Whiteboard"), true, slot(10, 11)))));
        assertEquals(Arrays.asList("H1"),
                ids(search.search(new SearchCriteria(50, set("microphone"), true, slot(10, 11)))));
    }

    @Test @DisplayName("booked resource is excluded for that slot, available for adjacent slots")
    void availability() {
        env.seed("EX-1", env.student, env.roomA, slot(10, 12));
        assertFalse(ids(search.search(new SearchCriteria(null, null, null, slot(11, 13)))).contains("R1"));
        assertTrue(ids(search.search(new SearchCriteria(null, null, null, slot(12, 13)))).contains("R1"));
        assertTrue(ids(search.search(new SearchCriteria(null, null, null, slot(9, 10)))).contains("R1"));
    }

    @Test @DisplayName("a cancelled reservation makes the resource available again")
    void cancelledFreesResource() {
        env.seed("EX-1", env.student, env.roomA, slot(10, 12), main.java.com.campus.reservations.model.ReservationStatus.CANCELLED);
        assertTrue(ids(search.search(new SearchCriteria(null, null, null, slot(10, 12)))).contains("R1"));
    }

    @Test @DisplayName("maintenance and operating hours remove resources from the results")
    void maintenanceAndHours() {
        assertFalse(ids(search.search(new SearchCriteria(null, null, null, slot(15, 16)))).contains("R2"));
        List<String> night = ids(search.search(new SearchCriteria(null, null, null, slot(21, 22))));
        assertEquals(Arrays.asList("H1"), night); // only the 24h hall is open at 21:00
    }

    @Test @DisplayName("no match returns an empty list (not null, not an exception)")
    void emptyResults() {
        List<ResourceView> result = search.search(new SearchCriteria(500, null, null, null));
        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test @DisplayName("invalid criteria return empty results and a readable validation message")
    void invalidCriteria() {
        SearchCriteria negative = new SearchCriteria(-5, null, null, null);
        SearchCriteria reversed = new SearchCriteria(null, null, null, slot(12, 10));
        SearchCriteria zeroLength = new SearchCriteria(null, null, null, slot(10, 10));
        assertTrue(search.search(negative).isEmpty());
        assertTrue(search.search(reversed).isEmpty());
        assertTrue(search.search(zeroLength).isEmpty());
        assertTrue(negative.validate().isPresent());
        assertTrue(reversed.validate().get().contains("invalid"));
        assertFalse(SearchCriteria.none().validate().isPresent());
    }

    @Test @DisplayName("criteria normalizes equipment and is not affected by later changes of the input set")
    void criteriaIsImmutable() {
        Set<String> input = set("Projector");
        SearchCriteria criteria = new SearchCriteria(null, input, null, null);
        input.add("Microscope");
        assertEquals(set("projector"), criteria.getRequiredEquipment());
        assertThrows(UnsupportedOperationException.class, () -> criteria.getRequiredEquipment().add("x"));
    }
}
