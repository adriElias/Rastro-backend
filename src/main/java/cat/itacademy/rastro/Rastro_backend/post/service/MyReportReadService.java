package cat.itacademy.rastro.Rastro_backend.post.service;

import cat.itacademy.rastro.Rastro_backend.post.dto.MyReportPageResponse;
import cat.itacademy.rastro.Rastro_backend.post.entity.PostType;
import cat.itacademy.rastro.Rastro_backend.post.repository.PostRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class MyReportReadService {
    private final PostRepository postRepository;

    public MyReportReadService(PostRepository postRepository) {
        this.postRepository = postRepository;
    }

    public MyReportPageResponse list(UUID ownerId, PostType type, int page, int size) {
        var reports = postRepository.findOwnedActiveReports(ownerId, type, PageRequest.of(page, size, Sort.by(
                Sort.Order.desc("createdDate"), Sort.Order.desc("id"))));
        return new MyReportPageResponse(
                reports.getContent().stream().map(cat.itacademy.rastro.Rastro_backend.post.dto.MyReportResponse::from).toList(),
                reports.getNumber(), reports.getSize(), reports.getTotalElements(), reports.getTotalPages(),
                reports.isFirst(), reports.isLast()
        );
    }

}
