package cat.itacademy.rastro.Rastro_backend.post.repository;

import cat.itacademy.rastro.Rastro_backend.post.entity.PostEntity;
import cat.itacademy.rastro.Rastro_backend.post.entity.PostType;
import cat.itacademy.rastro.Rastro_backend.post.dto.PublicReportRow;
import cat.itacademy.rastro.Rastro_backend.post.entity.PublicationStatusEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.repository.query.Param;

import java.util.UUID;
import java.util.Optional;

public interface PostRepository extends JpaRepository<PostEntity, UUID> {

    boolean existsByIdAndPhotoPublicId(UUID id, String photoPublicId);

    boolean existsByPhotoPublicId(String photoPublicId);

    @Query(value = "select exists(select 1 from moderation where post_id = :reportId)", nativeQuery = true)
    boolean existsModerationHistory(@Param("reportId") UUID reportId);

    @Query(value = """
            select new cat.itacademy.rastro.Rastro_backend.post.dto.PublicReportRow(
                p.id, p.postType, p.userId, p.title, p.description, animal.title, p.approxAge, p.ageUnit,
                p.lostAt, p.foundAt, p.searchRadius, p.photo, publication.title, p.createdDate,
                location.latitude, location.longitude, p.safekeeping
            )
            from PostEntity p, AnimalTypeEntity animal, PublicationStatusEntity publication, LocationEntity location
            where p.animalTypeId = animal.id
              and p.publicationStatusId = publication.id
              and p.locationId = location.id
              and p.postType = :postType
              and publication.title = 'ACTIVE'
            """,
            countQuery = """
            select count(p.id)
            from PostEntity p, AnimalTypeEntity animal, PublicationStatusEntity publication, LocationEntity location
            where p.animalTypeId = animal.id
              and p.publicationStatusId = publication.id
              and p.locationId = location.id
              and p.postType = :postType
              and publication.title = 'ACTIVE'
            """)
    Page<PublicReportRow> findPublicReports(@Param("postType") PostType postType, Pageable pageable);

    @Query(value = """
            select new cat.itacademy.rastro.Rastro_backend.post.dto.PublicReportRow(
                p.id, p.postType, p.userId, p.title, p.description, animal.title, p.approxAge, p.ageUnit,
                p.lostAt, p.foundAt, p.searchRadius, p.photo, publication.title, p.createdDate,
                location.latitude, location.longitude, p.safekeeping
            )
            from PostEntity p, AnimalTypeEntity animal, PublicationStatusEntity publication, LocationEntity location
            where p.animalTypeId = animal.id
              and p.publicationStatusId = publication.id
              and p.locationId = location.id
              and p.userId = :ownerId
              and publication.title = 'ACTIVE'
              and p.postType = coalesce(:postType, p.postType)
            """,
            countQuery = """
            select count(p.id)
            from PostEntity p, PublicationStatusEntity publication
            where p.publicationStatusId = publication.id
              and p.userId = :ownerId
              and publication.title = 'ACTIVE'
              and p.postType = coalesce(:postType, p.postType)
            """)
    Page<PublicReportRow> findOwnedActiveReports(
            @Param("ownerId") UUID ownerId,
            @Param("postType") PostType postType,
            Pageable pageable
    );

    @Query("""
            select new cat.itacademy.rastro.Rastro_backend.post.dto.PublicReportRow(
                p.id, p.postType, p.userId, p.title, p.description, animal.title, p.approxAge, p.ageUnit,
                p.lostAt, p.foundAt, p.searchRadius, p.photo, publication.title, p.createdDate,
                location.latitude, location.longitude, p.safekeeping
            )
            from PostEntity p, AnimalTypeEntity animal, PublicationStatusEntity publication, LocationEntity location
            where p.animalTypeId = animal.id
              and p.publicationStatusId = publication.id
              and p.locationId = location.id
              and p.postType = :postType
              and publication.title = 'ACTIVE'
              and p.id = :id
            """)
    Optional<PublicReportRow> findPublicReportById(@Param("id") UUID id, @Param("postType") PostType postType);

    @Query(value = """
            select owner.phone_number
            from post report
            join app_user owner on owner.id = report.user_id
            join publication_status publication on publication.id = report.publication_status_id
            where report.id = :id
              and report.post_type = CAST(:postType AS post_type_enum)
              and publication.title = 'ACTIVE'
              and report.owner_contact_allowed = true
            """, nativeQuery = true)
    Optional<String> findConsentedOwnerPhone(@Param("id") UUID id, @Param("postType") String postType);

    @Query("""
            select p from PostEntity p, PublicationStatusEntity publication
            where publication.id = p.publicationStatusId
              and publication.title = 'ACTIVE'
              and p.postType = :postType
              and p.userId = :ownerId
              and p.id = :id
            """)
    Optional<PostEntity> findOwnedActiveReport(
            @Param("id") UUID id,
            @Param("ownerId") UUID ownerId,
            @Param("postType") PostType postType
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select p from PostEntity p, PublicationStatusEntity publication
            where publication.id = p.publicationStatusId
              and publication.title = 'ACTIVE'
              and p.postType = :postType
              and p.userId = :ownerId
              and p.id = :id
            """)
    Optional<PostEntity> lockOwnedActiveReportForUpdate(
            @Param("id") UUID id,
            @Param("ownerId") UUID ownerId,
            @Param("postType") PostType postType
    );
}
