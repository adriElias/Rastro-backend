ALTER TABLE post
    ADD COLUMN photo_public_id VARCHAR(255);

CREATE UNIQUE INDEX uq_post_photo_public_id
    ON post (photo_public_id)
    WHERE photo_public_id IS NOT NULL;

COMMENT ON COLUMN post.photo_public_id IS
    'Cloudinary public identifier used for image lifecycle operations.';
