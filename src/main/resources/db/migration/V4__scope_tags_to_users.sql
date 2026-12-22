-- Scope tags to individual users

ALTER TABLE tags
    ADD COLUMN IF NOT EXISTS user_id INTEGER;

-- Backfill user_id for existing tags from the first board owning a memory that uses the tag
UPDATE tags t
SET user_id = sub.user_id
FROM (
    SELECT mt.tag_id, MIN(b.user_id) AS user_id
    FROM memory_tags mt
    JOIN memories m ON m.id = mt.memory_id
    JOIN boards b ON b.id = m.board_id
    GROUP BY mt.tag_id
) sub
WHERE t.id = sub.tag_id
  AND t.user_id IS NULL;

ALTER TABLE tags
    ADD CONSTRAINT fk_tag_user
        FOREIGN KEY (user_id)
            REFERENCES users(id)
            ON DELETE CASCADE;

CREATE INDEX IF NOT EXISTS idx_tags_user_id ON tags(user_id);
CREATE UNIQUE INDEX IF NOT EXISTS idx_tags_user_id_title ON tags(user_id, title);
