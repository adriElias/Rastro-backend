DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM post WHERE post_type = 'FOUND') THEN
        RAISE EXCEPTION USING
            ERRCODE = '23514',
            MESSAGE = 'Cannot add found_at: legacy FOUND reports exist without a reliable found date; resolve their dates before migrating';
    END IF;
END
$$;

ALTER TABLE post
    ADD COLUMN found_at TIMESTAMPTZ,
    ADD CONSTRAINT chk_post_lost_has_no_found_at
        CHECK (post_type <> 'LOST' OR found_at IS NULL),
    ADD CONSTRAINT chk_post_found_has_found_at
        CHECK (post_type <> 'FOUND' OR found_at IS NOT NULL),
    ADD CONSTRAINT chk_post_found_has_no_lost_at
        CHECK (post_type <> 'FOUND' OR lost_at IS NULL),
    ADD CONSTRAINT chk_post_found_at_not_after_creation
        CHECK (found_at IS NULL OR found_at <= created_date);

COMMENT ON COLUMN post.found_at IS
    'Date and time the animal was found; required only for FOUND reports and not later than created_date.';
