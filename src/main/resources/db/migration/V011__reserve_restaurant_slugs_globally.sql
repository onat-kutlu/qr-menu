-- restaurant_slugs is the single authority for current, historical and reserved
-- restaurant slugs. Existing data is validated; no values are rewritten.
DO $$
DECLARE
    conflict_list TEXT;
BEGIN
    WITH claims AS (
        SELECT id AS restaurant_id, slug
        FROM restaurants
        UNION ALL
        SELECT restaurant_id, old_slug
        FROM slug_history
        WHERE old_slug IS NOT NULL
        UNION ALL
        SELECT restaurant_id, new_slug
        FROM slug_history
    )
    SELECT string_agg(format('%s -> restaurants [%s]', slug, restaurant_ids), '; ' ORDER BY slug)
    INTO conflict_list
    FROM (
        SELECT lower(slug) AS slug,
               string_agg(DISTINCT restaurant_id::text, ', ' ORDER BY restaurant_id::text) AS restaurant_ids
        FROM claims
        WHERE btrim(slug) <> slug
           OR slug = ''
           OR slug <> lower(slug)
           OR lower(slug) ~ '[^a-z0-9-]|^-|-$|--'
        GROUP BY lower(slug)
        UNION ALL
        SELECT lower(slug) AS slug,
               string_agg(DISTINCT restaurant_id::text, ', ' ORDER BY restaurant_id::text)
        FROM claims
        GROUP BY lower(slug)
        HAVING COUNT(DISTINCT restaurant_id) > 1
    ) conflicts;

    IF conflict_list IS NOT NULL THEN
        RAISE EXCEPTION USING
            MESSAGE = format('Cannot reserve restaurant slugs; conflicting or invalid claims: %s', conflict_list),
            HINT = 'Resolve every listed restaurant slug conflict explicitly, then retry V011.';
    END IF;

    SELECT string_agg(request_id::text, ', ' ORDER BY request_id)
    INTO conflict_list
    FROM (
        SELECT request.id AS request_id
        FROM slug_change_requests request
        WHERE request.status = 'PENDING'
          AND (
              NOT EXISTS (
                  SELECT 1 FROM restaurants restaurant
                  WHERE restaurant.id = request.restaurant_id
                    AND restaurant.slug = request.current_slug
              )
              OR EXISTS (
                  SELECT 1
                  FROM (
                      SELECT id AS restaurant_id, slug FROM restaurants
                      UNION ALL
                      SELECT restaurant_id, old_slug FROM slug_history WHERE old_slug IS NOT NULL
                      UNION ALL
                      SELECT restaurant_id, new_slug FROM slug_history
                  ) claimed
                  WHERE lower(claimed.slug) = lower(request.requested_slug)
              )
              OR request.requested_slug <> lower(request.requested_slug)
              OR request.requested_slug ~ '[^a-z0-9-]|^-|-$|--'
          )
        UNION ALL
        SELECT request.id
        FROM slug_change_requests request
        WHERE request.status = 'PENDING'
          AND EXISTS (
              SELECT 1
              FROM slug_change_requests other
              WHERE other.status = 'PENDING'
                AND lower(other.requested_slug) = lower(request.requested_slug)
                AND other.id <> request.id
          )
    ) invalid_requests;

    IF conflict_list IS NOT NULL THEN
        RAISE EXCEPTION USING
            MESSAGE = format('Cannot reserve pending slug changes; invalid or duplicate request ids: %s', conflict_list),
            HINT = 'Explicitly reject or correct the listed slug-change requests, then retry V011.';
    END IF;
END
$$;

CREATE TABLE restaurant_slugs (
    id BIGSERIAL PRIMARY KEY,
    restaurant_id BIGINT NOT NULL REFERENCES restaurants(id) ON DELETE CASCADE,
    slug VARCHAR(100) NOT NULL,
    state VARCHAR(20) NOT NULL,
    slug_change_request_id BIGINT REFERENCES slug_change_requests(id) ON DELETE CASCADE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_restaurant_slugs_slug CHECK (
        slug = lower(slug)
        AND slug <> ''
        AND slug !~ '[^a-z0-9-]|^-|-$|--'
    ),
    CONSTRAINT chk_restaurant_slugs_state CHECK (state IN ('CURRENT', 'HISTORICAL', 'RESERVED')),
    CONSTRAINT chk_restaurant_slugs_reservation CHECK (
        (state = 'RESERVED') = (slug_change_request_id IS NOT NULL)
    )
);

INSERT INTO restaurant_slugs (restaurant_id, slug, state)
SELECT id, lower(slug), 'CURRENT'
FROM restaurants;

INSERT INTO restaurant_slugs (restaurant_id, slug, state)
SELECT historical.restaurant_id, lower(historical.slug), 'HISTORICAL'
FROM (
    SELECT restaurant_id, old_slug AS slug
    FROM slug_history
    WHERE old_slug IS NOT NULL
    UNION
    SELECT restaurant_id, new_slug AS slug
    FROM slug_history
) historical
WHERE NOT EXISTS (
    SELECT 1
    FROM restaurant_slugs registered
    WHERE registered.restaurant_id = historical.restaurant_id
      AND lower(registered.slug) = lower(historical.slug)
);

INSERT INTO restaurant_slugs (restaurant_id, slug, state, slug_change_request_id)
SELECT restaurant_id, lower(requested_slug), 'RESERVED', id
FROM slug_change_requests
WHERE status = 'PENDING';

CREATE UNIQUE INDEX uk_restaurant_slugs_normalized
    ON restaurant_slugs (lower(slug));
CREATE UNIQUE INDEX uk_restaurant_slugs_current
    ON restaurant_slugs (restaurant_id)
    WHERE state = 'CURRENT';
CREATE UNIQUE INDEX uk_restaurant_slugs_change_request
    ON restaurant_slugs (slug_change_request_id)
    WHERE slug_change_request_id IS NOT NULL;
CREATE UNIQUE INDEX uk_restaurants_slug_normalized
    ON restaurants (lower(slug));
