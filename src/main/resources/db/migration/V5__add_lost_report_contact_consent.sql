ALTER TABLE post
    ADD COLUMN owner_contact_allowed BOOLEAN NOT NULL DEFAULT FALSE;

COMMENT ON COLUMN post.owner_contact_allowed IS
    'Explicit per-report consent for authenticated visitors to view the owner phone number.';
