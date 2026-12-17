-- The menu_upload_limits row is authoritative for both quota and current-period
-- usage. V001 duplicated those values on restaurants; reject ambiguous data
-- rather than choosing one side silently.
DO $$
DECLARE
    conflict_list TEXT;
BEGIN
    SELECT string_agg(
        format(
            'restaurant %s (restaurant quota/used %s/%s, limit quota/used %s/%s)',
            restaurant.id,
            restaurant.monthly_upload_quota,
            restaurant.monthly_uploads_used,
            upload_limit.monthly_quota,
            upload_limit.uploads_used_this_month
        ),
        '; ' ORDER BY restaurant.id
    )
    INTO conflict_list
    FROM restaurants restaurant
    JOIN menu_upload_limits upload_limit ON upload_limit.restaurant_id = restaurant.id
    WHERE restaurant.monthly_upload_quota IS DISTINCT FROM upload_limit.monthly_quota
       OR restaurant.monthly_uploads_used IS DISTINCT FROM upload_limit.uploads_used_this_month
       OR upload_limit.monthly_quota <= 0
       OR upload_limit.uploads_used_this_month < 0
       OR upload_limit.uploads_used_this_month > upload_limit.monthly_quota
       OR upload_limit.reset_date IS DISTINCT FROM
          (date_trunc('month', CURRENT_DATE) + INTERVAL '1 month')::date;

    IF conflict_list IS NOT NULL THEN
        RAISE EXCEPTION USING
            MESSAGE = format('Cannot select an authoritative upload limit: %s', conflict_list),
            HINT = 'Reconcile each listed restaurant and menu_upload_limits pair explicitly, then retry V012.';
    END IF;
END
$$;

ALTER TABLE menu_upload_limits
    ADD COLUMN period_start DATE;

UPDATE menu_upload_limits
SET period_start = date_trunc('month', CURRENT_DATE)::date;

INSERT INTO menu_upload_limits (
    restaurant_id,
    monthly_quota,
    uploads_used_this_month,
    period_start,
    reset_date
)
SELECT
    restaurant.id,
    restaurant.monthly_upload_quota,
    restaurant.monthly_uploads_used,
    date_trunc('month', CURRENT_DATE)::date,
    (date_trunc('month', CURRENT_DATE) + INTERVAL '1 month')::date
FROM restaurants restaurant
WHERE NOT EXISTS (
    SELECT 1
    FROM menu_upload_limits upload_limit
    WHERE upload_limit.restaurant_id = restaurant.id
);

ALTER TABLE menu_upload_limits
    ALTER COLUMN period_start SET NOT NULL,
    DROP COLUMN reset_date;

ALTER TABLE menu_upload_limits
    ADD CONSTRAINT chk_menu_upload_limits_quota_positive CHECK (monthly_quota > 0),
    ADD CONSTRAINT chk_menu_upload_limits_usage_range CHECK (
        uploads_used_this_month >= 0
        AND uploads_used_this_month <= monthly_quota
    );

ALTER TABLE restaurants
    DROP COLUMN monthly_upload_quota,
    DROP COLUMN monthly_uploads_used;
