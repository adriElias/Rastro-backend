package cat.itacademy.rastro.Rastro_backend.post.service;

import cat.itacademy.rastro.Rastro_backend.post.dto.PublicReportRow;
import cat.itacademy.rastro.Rastro_backend.post.entity.PostType;
import cat.itacademy.rastro.Rastro_backend.post.repository.PostRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FoundReportReadServiceTest {
    private final PostRepository repository = org.mockito.Mockito.mock(PostRepository.class);
    private final FoundReportReadService service = new FoundReportReadService(repository);

    @Test
    void listsFoundReportsWithApproximateCoordinatesAndExplicitFoundFields() {
        UUID ownerId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        PublicReportRow row = row(id, ownerId);
        when(repository.findPublicReports(eq(PostType.FOUND), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(row)));

        var page = service.list(0, 12, ownerId);

        assertEquals(1, page.totalElements());
        var found = page.content().getFirst();
        assertEquals(Instant.parse("2026-12-15T16:30:00Z"), found.foundAt());
        assertTrue(found.isSafekeeping());
        assertEquals(new BigDecimal("41.39"), found.approximateLatitude());
        assertEquals(new BigDecimal("2.17"), found.approximateLongitude());
        assertTrue(found.isOwner());
        org.mockito.ArgumentCaptor<PageRequest> pageRequest = org.mockito.ArgumentCaptor.forClass(PageRequest.class);
        verify(repository).findPublicReports(eq(PostType.FOUND), pageRequest.capture());
        assertEquals(Sort.by(Sort.Order.desc("createdDate"), Sort.Order.desc("id")), pageRequest.getValue().getSort());
    }

    @Test
    void onlyReturnsActiveFoundDetailsAndConsentedPhone() {
        UUID id = UUID.randomUUID();
        when(repository.findPublicReportById(id, PostType.FOUND)).thenReturn(Optional.of(row(id, UUID.randomUUID())));
        when(repository.findConsentedOwnerPhone(id, PostType.FOUND.name())).thenReturn(Optional.of("+34600111222"));

        assertFalse(service.get(id, null).isOwner());
        assertEquals("+34600111222", service.getContact(id).phoneNumber());

        when(repository.findPublicReportById(id, PostType.FOUND)).thenReturn(Optional.empty());
        assertThrows(FoundReportNotFoundException.class, () -> service.get(id, null));
        assertThrows(FoundReportNotFoundException.class, () -> service.getContact(id));
    }

    private PublicReportRow row(UUID id, UUID ownerId) {
        return new PublicReportRow(id, PostType.FOUND, ownerId, "Found dog", "Description", "DOG", 2,
                cat.itacademy.rastro.Rastro_backend.post.entity.AgeUnit.YEARS, null,
                Instant.parse("2026-12-15T16:30:00Z"), new BigDecimal("5.00"), null,
                "ACTIVE", Instant.parse("2026-12-15T17:00:00Z"), new BigDecimal("41.387400"),
                new BigDecimal("2.168600"), true);
    }
}
