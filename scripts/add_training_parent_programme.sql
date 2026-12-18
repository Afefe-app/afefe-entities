-- =============================================================================
-- Hierarchy remap: Programme (root Training) → Training (child) → Track → …
-- =============================================================================
-- Adds trainings.parent_programme_id (self-FK).
-- Backfills children that share the same string programmeId as a root row.
-- Safe to re-run.
-- =============================================================================

BEGIN;

ALTER TABLE trainings
    ADD COLUMN IF NOT EXISTS parent_programme_id uuid;

CREATE INDEX IF NOT EXISTS idx_trainings_parent_programme
    ON trainings (parent_programme_id);

-- Backfill: child rows that share external programmeId with a distinct root row
-- in the same org. Prefer published roots, then newest updated_at.
UPDATE trainings child
SET parent_programme_id = parent.id
FROM trainings parent
WHERE child.parent_programme_id IS NULL
  AND child.id <> parent.id
  AND child.org_id = parent.org_id
  AND parent.parent_programme_id IS NULL
  AND child.programme_id IS NOT NULL
  AND btrim(child.programme_id) <> ''
  AND (
        parent.programme_id = child.programme_id
        OR parent.id::text = child.programme_id
      )
  AND parent.id = (
        SELECT p2.id
        FROM trainings p2
        WHERE p2.org_id = child.org_id
          AND p2.parent_programme_id IS NULL
          AND p2.id <> child.id
          AND (
                p2.programme_id = child.programme_id
                OR p2.id::text = child.programme_id
              )
        ORDER BY
          CASE WHEN p2.status = 'PUBLISHED' THEN 0 ELSE 1 END,
          p2.updated_at DESC NULLS LAST
        LIMIT 1
      );

-- Prevent a row from parenting itself if any bad data snuck in
UPDATE trainings
SET parent_programme_id = NULL
WHERE parent_programme_id = id;

COMMIT;
