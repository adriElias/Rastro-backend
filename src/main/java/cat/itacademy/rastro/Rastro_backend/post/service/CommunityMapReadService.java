package cat.itacademy.rastro.Rastro_backend.post.service;

import cat.itacademy.rastro.Rastro_backend.post.dto.CommunityMapReportResponse;
import cat.itacademy.rastro.Rastro_backend.post.dto.CommunityMapReportsResponse;
import cat.itacademy.rastro.Rastro_backend.post.entity.PostType;
import cat.itacademy.rastro.Rastro_backend.post.repository.CommunityMapReportProjection;
import cat.itacademy.rastro.Rastro_backend.post.repository.PostRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class CommunityMapReadService {
    public static final int MAX_RESULTS = 200;
    private static final int LOOKAHEAD_SIZE = MAX_RESULTS + 1;

    private final PostRepository postRepository;

    public CommunityMapReadService(PostRepository postRepository) {
        this.postRepository = postRepository;
    }

    public CommunityMapReportsResponse list(String west, String south, String east, String north, String type) {
        CommunityMapBounds bounds = CommunityMapBounds.parse(west, south, east, north);
        String validatedType = parseType(type);
        List<CommunityMapReportProjection> rows = postRepository.findCommunityMapReports(
                validatedType, bounds.west(), bounds.south(), bounds.east(), bounds.north(),
                LOOKAHEAD_SIZE);
        boolean limitReached = rows.size() > MAX_RESULTS;
        List<CommunityMapReportResponse> reports = rows.stream()
                .limit(MAX_RESULTS)
                .map(CommunityMapReadService::toResponse)
                .toList();
        return new CommunityMapReportsResponse(reports, limitReached);
    }

    private static String parseType(String type) {
        if (type == null) return null;
        try {
            return PostType.valueOf(type).name();
        } catch (IllegalArgumentException exception) {
            throw new InvalidCommunityMapRequestException(Map.of("type", "must be LOST or FOUND"));
        }
    }

    private static CommunityMapReportResponse toResponse(CommunityMapReportProjection row) {
        return new CommunityMapReportResponse(row.getId(), row.getType(), row.getTitle(), row.getAnimalType(),
                row.getApproxAge(), row.getAgeUnit(), row.getReportDate(), row.getPhotoUrl(),
                row.getApproximateLatitude(), row.getApproximateLongitude());
    }
}
