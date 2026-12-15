package cat.itacademy.rastro.Rastro_backend.post.service;

import cat.itacademy.rastro.Rastro_backend.post.dto.LostReportContactResponse;
import cat.itacademy.rastro.Rastro_backend.post.dto.LostReportPageResponse;
import cat.itacademy.rastro.Rastro_backend.post.dto.LostReportResponse;
import cat.itacademy.rastro.Rastro_backend.post.dto.LostReportRow;
import cat.itacademy.rastro.Rastro_backend.post.entity.PostType;
import cat.itacademy.rastro.Rastro_backend.post.repository.PostRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.math.RoundingMode;
import java.util.UUID;

@Service
public class LostReportReadService {

    public static final int DEFAULT_PAGE_SIZE = 12;
    public static final int MAX_PAGE_SIZE = 50;

    private final PostRepository postRepository;

    public LostReportReadService(PostRepository postRepository) {
        this.postRepository = postRepository;
    }

    public LostReportPageResponse list(int page, int size, UUID viewerId) {
        Page<LostReportRow> reports = postRepository.findPublicReports(
                PostType.LOST,
                PageRequest.of(page, size, Sort.by(
                        Sort.Order.desc("createdDate"),
                        Sort.Order.desc("id")
                ))
        );
        return new LostReportPageResponse(
                reports.getContent().stream().map(row -> toResponse(row, viewerId)).toList(),
                reports.getNumber(), reports.getSize(), reports.getTotalElements(), reports.getTotalPages(),
                reports.isFirst(), reports.isLast()
        );
    }

    public LostReportResponse get(UUID id, UUID viewerId) {
        LostReportRow row = postRepository.findPublicReportById(id, PostType.LOST)
                .orElseThrow(LostReportNotFoundException::new);
        return toResponse(row, viewerId);
    }

    public LostReportContactResponse getContact(UUID id) {
        postRepository.findPublicReportById(id, PostType.LOST)
                .orElseThrow(LostReportNotFoundException::new);
        return new LostReportContactResponse(postRepository.findConsentedOwnerPhone(id).orElse(null));
    }

    private LostReportResponse toResponse(LostReportRow row, UUID viewerId) {
        return new LostReportResponse(
                row.id(), row.title(), row.description(), row.animalType(), row.approxAge(), row.ageUnit(),
                row.lostAt(), row.searchRadiusKm(), row.photoUrl(), row.status(), row.createdAt(),
                row.latitude().setScale(2, RoundingMode.HALF_UP),
                row.longitude().setScale(2, RoundingMode.HALF_UP),
                viewerId != null && viewerId.equals(row.ownerId())
        );
    }
}
