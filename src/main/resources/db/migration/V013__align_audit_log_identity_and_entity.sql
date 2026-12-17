-- Align the final schema with AuditLog (Long id and optional entity metadata
-- as a pair, because login/logout events do not identify a domain entity).
ALTER TABLE audit_logs ALTER COLUMN id TYPE BIGINT;

DO $$
DECLARE
    invalid_ids TEXT;
BEGIN
    SELECT string_agg(id::text, ', ' ORDER BY id)
    INTO invalid_ids
    FROM audit_logs
    WHERE (entity_type IS NULL) IS DISTINCT FROM (entity_id IS NULL);

    IF invalid_ids IS NOT NULL THEN
        RAISE EXCEPTION USING
            MESSAGE = format(
                'Cannot align audit entity metadata; entity_type/entity_id must be set together (ids: %s)',
                invalid_ids
            ),
            HINT = 'Correct or deliberately clear both audit entity fields for each listed row, then retry V013.';
    END IF;
END
$$;

ALTER TABLE audit_logs
    ALTER COLUMN entity_type DROP NOT NULL,
    ALTER COLUMN entity_id DROP NOT NULL,
    ADD CONSTRAINT chk_audit_logs_entity_pair CHECK (
        (entity_type IS NULL) = (entity_id IS NULL)
    );
