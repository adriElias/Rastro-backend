package cat.itacademy.rastro.Rastro_backend.post.service;

import cat.itacademy.rastro.Rastro_backend.post.dto.LostReportContactResponse;
import cat.itacademy.rastro.Rastro_backend.post.dto.LostReportPageResponse;
import cat.itacademy.rastro.Rastro_backend.post.dto.LostReportResponse;
import cat.itacademy.rastro.Rastro_backend.post.entity.PostType;
import cat.itacademy.rastro.Rastro_backend.post.repository.PostRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class LostReportReadService {

    public static final int DEFAULT_PAGE_SIZE = ReportPagination.DEFAULT_SIZE;
    public static final int MAX_PAGE_SIZE = ReportPagination.MAX_SIZE;

    private final PostRepository postRepository;

    public LostReportReadService(PostRepository postRepository) {
        this.postRepository = postRepository;
    }

    public LostReportPageResponse list(int page, int size, UUID viewerId) {
        Page<cat.itacademy.rastro.Rastro_backend.post.dto.PublicReportRow> reports = postRepository.findPublicReports(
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
        var row = postRepository.findPublicReportById(id, PostType.LOST)
                .orElseThrow(LostReportNotFoundException::new);
        return toResponse(row, viewerId);
    }

    public LostReportContactResponse getContact(UUID id) {
        postRepository.findPublicReportById(id, PostType.LOST)
                .orElseThrow(LostReportNotFoundException::new);
        return new LostReportContactResponse(postRepository.findConsentedOwnerPhone(id, PostType.LOST.name()).orElse(null));
    }

    private LostReportResponse toResponse(cat.itacademy.rastro.Rastro_backend.post.dto.PublicReportRow row, UUID viewerId) {
        PublicReportReadSupport.Fields fields = PublicReportReadSupport.fields(row, viewerId);
        return new LostReportResponse(
                fields.id(), fields.title(), fields.description(), fields.animalType(), fields.approxAge(), fields.ageUnit(),
                row.lostAt(), fields.searchRadiusKm(), fields.photoUrl(), fields.status(), fields.createdAt(),
                fields.approximateLatitude(), fields.approximateLongitude(), fields.isOwner()
        );
    }
}
