package cat.itacademy.rastro.Rastro_backend.image.model;

import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImagePublicId;

import java.util.Objects;

public record StoredImage(ImagePublicId publicId, String secureUrl) {
    public StoredImage {
        Objects.requireNonNull(publicId, "publicId");
        Objects.requireNonNull(secureUrl, "secureUrl");
    }
}
