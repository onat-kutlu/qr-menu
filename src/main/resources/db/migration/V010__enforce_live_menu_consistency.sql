-- Do not repair invalid menu state automatically: report the rows and require an
-- explicit operational decision before retrying this migration.
DO $$
DECLARE
    invalid_count BIGINT;
    invalid_ids TEXT;
BEGIN
    SELECT COUNT(*), string_agg(id::text, ', ' ORDER BY id)
    INTO invalid_count, invalid_ids
    FROM menu_versions
    WHERE (status::text = 'LIVE') IS DISTINCT FROM is_live;

    IF invalid_count > 0 THEN
        RAISE EXCEPTION USING
            MESSAGE = format(
                'Cannot constrain menu_versions live state: %s invalid row(s) found (ids: %s)',
                invalid_count,
                invalid_ids
            ),
            HINT = 'Explicitly reconcile status and is_live for the reported menu versions, then retry the migration.';
    END IF;
END
$$;

ALTER TABLE menu_versions
    ADD CONSTRAINT chk_menu_versions_live_consistency
    CHECK ((status::text = 'LIVE') IS NOT DISTINCT FROM is_live);
