package cat.itacademy.rastro.Rastro_backend.post.service;

import cat.itacademy.rastro.Rastro_backend.post.dto.FoundReportContactResponse;
import cat.itacademy.rastro.Rastro_backend.post.dto.FoundReportPageResponse;
import cat.itacademy.rastro.Rastro_backend.post.dto.FoundReportResponse;
import cat.itacademy.rastro.Rastro_backend.post.dto.PublicReportRow;
import cat.itacademy.rastro.Rastro_backend.post.entity.PostType;
import cat.itacademy.rastro.Rastro_backend.post.repository.PostRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class FoundReportReadService {
    private final PostRepository postRepository;

    public FoundReportReadService(PostRepository postRepository) {
        this.postRepository = postRepository;
    }

    public FoundReportPageResponse list(int page, int size, UUID viewerId) {
        var reports = postRepository.findPublicReports(PostType.FOUND, PageRequest.of(page, size, Sort.by(
                Sort.Order.desc("createdDate"), Sort.Order.desc("id"))));
        return new FoundReportPageResponse(reports.getContent().stream().map(row -> toResponse(row, viewerId)).toList(),
                reports.getNumber(), reports.getSize(), reports.getTotalElements(), reports.getTotalPages(),
                reports.isFirst(), reports.isLast());
    }

    public FoundReportResponse get(UUID id, UUID viewerId) {
        return toResponse(postRepository.findPublicReportById(id, PostType.FOUND)
                .orElseThrow(FoundReportNotFoundException::new), viewerId);
    }

    public FoundReportContactResponse getContact(UUID id) {
        postRepository.findPublicReportById(id, PostType.FOUND).orElseThrow(FoundReportNotFoundException::new);
        return new FoundReportContactResponse(
                postRepository.findConsentedOwnerPhone(id, PostType.FOUND.name()).orElse(null));
    }

    private FoundReportResponse toResponse(PublicReportRow row, UUID viewerId) {
        PublicReportReadSupport.Fields fields = PublicReportReadSupport.fields(row, viewerId);
        return new FoundReportResponse(fields.id(), fields.title(), fields.description(), fields.animalType(), row.foundAt(),
                row.isSafekeeping(), fields.approxAge(), fields.ageUnit(), fields.searchRadiusKm(), fields.photoUrl(),
                fields.status(), fields.createdAt(), fields.approximateLatitude(), fields.approximateLongitude(), fields.isOwner());
    }
}
