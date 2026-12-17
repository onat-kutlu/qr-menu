-- Platform roles belong in users.global_role. Do not rewrite existing rows here:
-- conflicting memberships require an explicit operational decision and retry.
DO $$
DECLARE
    conflicting_count BIGINT;
    conflicting_ids TEXT;
BEGIN
    SELECT COUNT(*), string_agg(id::text, ', ' ORDER BY id)
    INTO conflicting_count, conflicting_ids
    FROM company_users
    WHERE role::text NOT IN ('COMPANY_ADMIN', 'COMPANY_USER');

    IF conflicting_count > 0 THEN
        RAISE EXCEPTION USING
            MESSAGE = format(
                'Cannot constrain company_users.role: %s conflicting row(s) found (ids: %s)',
                conflicting_count,
                conflicting_ids
            ),
            HINT = 'Move legitimate platform authority to users.global_role or explicitly assign a valid company role, then retry the migration.';
    END IF;
END
$$;

ALTER TABLE company_users
    ADD CONSTRAINT chk_company_users_membership_role
    CHECK (role::text IN ('COMPANY_ADMIN', 'COMPANY_USER'));
