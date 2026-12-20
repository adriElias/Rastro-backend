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
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.mock;

class MyReportReadServiceTest {
    private final PostRepository postRepository = mock(PostRepository.class);
    private final MyReportReadService service = new MyReportReadService(postRepository);

    @Test
    void shouldMapMixedRowsToSafePageResponseAndQueryWithStableOrdering() {
        UUID ownerId = UUID.randomUUID();
        UUID foundId = UUID.randomUUID();
        Instant createdAt = Instant.parse("2026-12-10T12:00:00Z");
        PublicReportRow found = new PublicReportRow(foundId, PostType.FOUND, ownerId, "Found dog", "Description",
                "DOG", 3, null, null, createdAt, new BigDecimal("2.50"), null, "ACTIVE", createdAt,
                new BigDecimal("41.38"), new BigDecimal("2.16"), true);
        PageRequest pageable = PageRequest.of(1, 5, Sort.by(Sort.Order.desc("createdDate"), Sort.Order.desc("id")));
        when(postRepository.findOwnedActiveReports(ownerId, null, pageable))
                .thenReturn(new PageImpl<>(List.of(found), pageable, 6));

        var result = service.list(ownerId, null, 1, 5);

        assertEquals(1, result.content().size());
        assertEquals(PostType.FOUND, result.content().getFirst().type());
        assertEquals("Found dog", result.content().getFirst().title());
        assertEquals(createdAt, result.content().getFirst().createdAt());
        assertEquals(6, result.totalElements());
        assertEquals(2, result.totalPages());
        verify(postRepository).findOwnedActiveReports(ownerId, null, pageable);
    }
}
