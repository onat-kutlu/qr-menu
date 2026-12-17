DO $$
DECLARE
    duplicate_hashes TEXT;
    duplicate_versions TEXT;
    invalid_hash_ids TEXT;
BEGIN
    SELECT string_agg(id::text, ', ' ORDER BY id)
    INTO invalid_hash_ids
    FROM menu_versions
    WHERE file_hash IS NULL
       OR length(file_hash) <> 64
       OR file_hash !~ '^[0-9a-fA-F]+$';

    SELECT string_agg(
        format('restaurant %s / hash %s (ids %s)', restaurant_id, file_hash, ids),
        '; ' ORDER BY restaurant_id, file_hash
    )
    INTO duplicate_hashes
    FROM (
        SELECT restaurant_id, file_hash, string_agg(id::text, ', ' ORDER BY id) AS ids
        FROM menu_versions
        GROUP BY restaurant_id, file_hash
        HAVING COUNT(*) > 1
    ) duplicates;

    SELECT string_agg(
        format('restaurant %s / %s / version %s (ids %s)', restaurant_id, language, version_number, ids),
        '; ' ORDER BY restaurant_id, language::text, version_number
    )
    INTO duplicate_versions
    FROM (
        SELECT restaurant_id, language, version_number, string_agg(id::text, ', ' ORDER BY id) AS ids
        FROM menu_versions
        GROUP BY restaurant_id, language, version_number
        HAVING COUNT(*) > 1
    ) duplicates;

    IF invalid_hash_ids IS NOT NULL OR duplicate_hashes IS NOT NULL OR duplicate_versions IS NOT NULL THEN
        RAISE EXCEPTION USING
            MESSAGE = format(
                'Cannot enforce menu upload identity; invalid hash ids: %s; duplicate hashes: %s; duplicate versions: %s',
                COALESCE(invalid_hash_ids, 'none'),
                COALESCE(duplicate_hashes, 'none'),
                COALESCE(duplicate_versions, 'none')
            ),
            HINT = 'Resolve the listed duplicate menu rows explicitly, then retry V014.';
    END IF;
END
$$;

ALTER TABLE menu_versions
    ADD COLUMN quota_period_start DATE;

UPDATE menu_versions
SET quota_period_start = date_trunc('month', created_at)::date;

ALTER TABLE menu_versions
    ALTER COLUMN quota_period_start SET NOT NULL,
    ADD CONSTRAINT chk_menu_versions_version_positive CHECK (version_number > 0),
    ADD CONSTRAINT chk_menu_versions_hash_length CHECK (
        length(file_hash) = 64 AND file_hash ~ '^[0-9a-fA-F]+$'
    );

CREATE UNIQUE INDEX uk_menu_versions_file_hash
    ON menu_versions (restaurant_id, file_hash);
