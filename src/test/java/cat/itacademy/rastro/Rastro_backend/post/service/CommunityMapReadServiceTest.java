package cat.itacademy.rastro.Rastro_backend.post.service;

import cat.itacademy.rastro.Rastro_backend.post.repository.CommunityMapReportProjection;
import cat.itacademy.rastro.Rastro_backend.post.repository.PostRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CommunityMapReadServiceTest {
    private final PostRepository repository = mock(PostRepository.class);
    private final CommunityMapReadService service = new CommunityMapReadService(repository);

    @Test
    void requestsOnlyTheDatabaseLookaheadRowsAndMapsMinimalPublicFields() {
        CommunityMapReportProjection row = mock(CommunityMapReportProjection.class);
        UUID id = UUID.randomUUID();
        when(repository.findCommunityMapReports(eq("FOUND"), eq(new BigDecimal("2.1")), eq(new BigDecimal("41.3")),
                eq(new BigDecimal("2.2")), eq(new BigDecimal("41.4")), eq(201)))
                .thenReturn(List.of(row));
        when(row.getId()).thenReturn(id);
        when(row.getType()).thenReturn("FOUND");
        when(row.getTitle()).thenReturn("Found dog");
        when(row.getAnimalType()).thenReturn("DOG");
        when(row.getReportDate()).thenReturn(Instant.parse("2026-12-01T10:00:00Z"));
        when(row.getApproximateLatitude()).thenReturn(new BigDecimal("41.39"));
        when(row.getApproximateLongitude()).thenReturn(new BigDecimal("2.17"));

        var result = service.list("2.1", "41.3", "2.2", "41.4", "FOUND");

        assertEquals(1, result.reports().size());
        assertEquals(id, result.reports().getFirst().id());
        assertEquals("FOUND", result.reports().getFirst().type());
        assertEquals(Instant.parse("2026-12-01T10:00:00Z"), result.reports().getFirst().reportDate());
        assertEquals(new BigDecimal("41.39"), result.reports().getFirst().approximateLatitude());
        assertFalse(result.limitReached());
        verify(repository).findCommunityMapReports(eq("FOUND"), eq(new BigDecimal("2.1")), eq(new BigDecimal("41.3")),
                eq(new BigDecimal("2.2")), eq(new BigDecimal("41.4")), eq(201));
    }

    @Test
    void rejectsUnsupportedTypesBeforeQueryingTheDatabase() {
        assertThrows(InvalidCommunityMapRequestException.class,
                () -> service.list("2.1", "41.3", "2.2", "41.4", "REUNITED"));
        verify(repository, never()).findCommunityMapReports(
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.anyInt());
    }
}
