package cat.itacademy.rastro.Rastro_backend.image.model.valueobject;

import org.junit.jupiter.api.Test;

import java.util.UUID;
import cat.itacademy.rastro.Rastro_backend.post.entity.PostType;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ImagePublicIdTest {

    @Test
    void shouldPreserveTheApprovedLostReportPublicId() {
        UUID reportId = UUID.fromString("97acb624-6dc7-4e3d-8088-e8172c933a58");

        assertEquals("rastro/lost-reports/97acb624-6dc7-4e3d-8088-e8172c933a58",
                ImagePublicId.forLostReport(reportId).value());
    }

    @Test
    void shouldUseAnIndependentManagedNamespaceForFoundReports() {
        UUID reportId = UUID.fromString("97acb624-6dc7-4e3d-8088-e8172c933a58");

        assertEquals("rastro/found-reports/97acb624-6dc7-4e3d-8088-e8172c933a58",
                ImagePublicId.forFoundReport(reportId).value());
    }

    @Test
    void shouldAcceptAValidGenericPublicIdWithoutBindingTheTypeToLostReports() {
        assertEquals("assets/animal-photos/photo_01", new ImagePublicId("assets/animal-photos/photo_01").value());
    }

    @Test
    void shouldRejectNullBlankMalformedAndOverlongIdentifiers() {
        assertThrows(IllegalArgumentException.class, () -> new ImagePublicId(null));
        assertThrows(IllegalArgumentException.class, () -> new ImagePublicId(" "));
        assertThrows(IllegalArgumentException.class, () -> new ImagePublicId("/assets/photo"));
        assertThrows(IllegalArgumentException.class, () -> new ImagePublicId("assets//photo"));
        assertThrows(IllegalArgumentException.class, () -> new ImagePublicId("assets/photo name"));
        assertThrows(IllegalArgumentException.class, () -> new ImagePublicId("a".repeat(256)));
        assertThrows(IllegalArgumentException.class, () -> ImagePublicId.forLostReport(null));
    }

    @Test
    void shouldHaveValueBasedEquality() {
        assertEquals(new ImagePublicId("assets/photo"), new ImagePublicId("assets/photo"));
    }

    @Test
    void recognizesOnlyCanonicalManagedImageIdsWithinTheirReportTypeNamespace() {
        UUID reportId = UUID.randomUUID();
        UUID imageId = UUID.randomUUID();
        String base = ImagePublicId.forFoundReport(reportId).value();
        String nested = ImagePublicId.forFoundReportImage(reportId, imageId).value();

        assertEquals(new ImagePublicId(base), ImagePublicId.managedReportImage(PostType.FOUND, reportId, base));
        assertEquals(new ImagePublicId(nested), ImagePublicId.managedReportImage(PostType.FOUND, reportId, nested));
        assertEquals(null, ImagePublicId.managedReportImage(PostType.LOST, reportId, base));
        assertEquals(null, ImagePublicId.managedReportImage(PostType.FOUND, reportId, "external/photo"));
        assertEquals(null, ImagePublicId.managedReportImage(PostType.FOUND, reportId, base + "/not-a-uuid"));
    }
}
